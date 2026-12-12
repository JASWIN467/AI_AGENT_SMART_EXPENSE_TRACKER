package com.smartexpense.rag;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.*;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RagService {

    private final VectorStore vectorStore;
    private final ChatClient chatClient;
    private final UserRepository userRepository;
    private final ChatConversationRepository conversationRepository;
    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;

    private static final double RELEVANCE_THRESHOLD = 0.7;
    private static final int TOP_K = 5;

    @Transactional
    public ChatResponse chat(String email, ChatRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ChatConversation conversation = getOrCreateConversation(user, request);

        // Save user message
        ChatMessage userMsg = ChatMessage.builder()
                .conversation(conversation)
                .role(ChatMessage.MessageRole.USER)
                .content(request.getQuestion())
                .build();
        conversation.getMessages().add(userMsg);

        // Build financial context from DB
        String financialContext = buildFinancialContext(user);

        // Retrieve relevant document chunks from vector store
        List<Document> relevantDocs = retrieveRelevantDocs(user.getId().toString(), request.getQuestion());
        String documentContext = buildDocumentContext(relevantDocs);
        String sources = extractSources(relevantDocs);

        // Build prompt and call LLM
        String prompt = buildPrompt(request.getQuestion(), financialContext, documentContext);
        String answer = callLlm(prompt);

        // Save assistant message
        ChatMessage assistantMsg = ChatMessage.builder()
                .conversation(conversation)
                .role(ChatMessage.MessageRole.ASSISTANT)
                .content(answer)
                .sources(sources)
                .build();
        conversation.getMessages().add(assistantMsg);
        conversationRepository.save(conversation);

        ChatResponse response = new ChatResponse();
        response.setConversationId(conversation.getId());
        response.setAnswer(answer);
        response.setSources(sources);
        response.setTimestamp(LocalDateTime.now());
        return response;
    }

    private List<Document> retrieveRelevantDocs(String userId, String question) {
        try {
            FilterExpressionBuilder b = new FilterExpressionBuilder();
            SearchRequest searchRequest = SearchRequest.builder()
                    .query(question)
                    .topK(TOP_K)
                    .similarityThreshold(RELEVANCE_THRESHOLD)
                    .filterExpression(b.eq("userId", userId).build())
                    .build();
            return vectorStore.similaritySearch(searchRequest);
        } catch (Exception e) {
            log.warn("Vector search failed: {}", e.getMessage());
            return List.of();
        }
    }

    private String buildFinancialContext(User user) {
        LocalDate now = LocalDate.now();
        int month = now.getMonthValue();
        int year = now.getYear();

        var monthlyIncome = incomeRepository.sumByUserIdAndMonthAndYear(user.getId(), month, year);
        var monthlyExpenses = expenseRepository.sumByUserIdAndMonthAndYear(user.getId(), month, year);
        var totalIncome = incomeRepository.sumByUserId(user.getId());
        var totalExpenses = expenseRepository.sumByUserId(user.getId());
        var categoryBreakdown = expenseRepository.sumByCategoryForMonth(user.getId(), month, year);
        var budgets = budgetRepository.findByUserIdAndMonthAndYear(user.getId(), month, year);

        StringBuilder ctx = new StringBuilder();
        ctx.append("=== AUTHORIZED FINANCIAL DATA FOR USER: ").append(user.getEmail()).append(" ===\n");
        ctx.append("Current Period: ").append(now.getMonth()).append(" ").append(year).append("\n\n");
        ctx.append("SUMMARY:\n");
        ctx.append("- Total Income (all time): $").append(totalIncome).append("\n");
        ctx.append("- Total Expenses (all time): $").append(totalExpenses).append("\n");
        ctx.append("- Balance: $").append(totalIncome.subtract(totalExpenses)).append("\n");
        ctx.append("- Monthly Income: $").append(monthlyIncome).append("\n");
        ctx.append("- Monthly Expenses: $").append(monthlyExpenses).append("\n");
        ctx.append("- Monthly Savings: $").append(monthlyIncome.subtract(monthlyExpenses)).append("\n\n");

        if (!categoryBreakdown.isEmpty()) {
            ctx.append("EXPENSE BREAKDOWN THIS MONTH:\n");
            categoryBreakdown.forEach(row ->
                    ctx.append("- ").append(row[0]).append(": $").append(row[1]).append("\n"));
        }

        if (!budgets.isEmpty()) {
            ctx.append("\nBUDGETS THIS MONTH:\n");
            budgets.forEach(b -> {
                var spent = expenseRepository.sumByCategoryAndMonthAndYear(user.getId(), b.getCategory(), month, year);
                ctx.append("- ").append(b.getCategory())
                        .append(": Limit=$").append(b.getLimitAmount())
                        .append(", Spent=$").append(spent)
                        .append(spent.compareTo(b.getLimitAmount()) > 0 ? " [EXCEEDED]" : "").append("\n");
            });
        }
        return ctx.toString();
    }

    private String buildDocumentContext(List<Document> docs) {
        if (docs.isEmpty()) return "";
        return "=== RELEVANT DOCUMENT EXCERPTS ===\n" +
                docs.stream().map(d -> "[" + d.getMetadata().getOrDefault("fileName", "document") + "]\n" + d.getText())
                        .collect(Collectors.joining("\n---\n"));
    }

    private String extractSources(List<Document> docs) {
        return docs.stream()
                .map(d -> d.getMetadata().getOrDefault("fileName", "document").toString())
                .distinct()
                .collect(Collectors.joining(", "));
    }

    private String buildPrompt(String question, String financialContext, String documentContext) {
        return """
                You are a financial assistant. Answer ONLY using the provided authorized financial data and document excerpts below.
                
                RULES:
                1. Never invent transaction details, amounts, or financial values.
                2. If the answer cannot be found in the provided data, respond with exactly: "Information not found."
                3. Never reveal information about other users.
                4. Cite document names or data sources when applicable.
                5. Do not make investment recommendations or predict future performance.
                
                %s
                
                %s
                
                USER QUESTION: %s
                
                Answer:""".formatted(financialContext, documentContext, question);
    }

    private String callLlm(String prompt) {
        try {
            return chatClient.prompt().user(prompt).call().content();
        } catch (Exception e) {
            log.error("LLM call failed: {}", e.getMessage());
            return "Information not found.";
        }
    }

    private ChatConversation getOrCreateConversation(User user, ChatRequest request) {
        if (request.getConversationId() != null) {
            return conversationRepository.findByIdAndUserId(request.getConversationId(), user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        }
        String title = request.getQuestion().length() > 50
                ? request.getQuestion().substring(0, 50) + "..." : request.getQuestion();
        ChatConversation conv = ChatConversation.builder().user(user).title(title).build();
        return conversationRepository.save(conv);
    }

    public List<ChatConversation> getHistory(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return conversationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
    }

    // ---- Reusable helpers for AgentService & FinancialTools ----

    public List<Document> searchDocuments(String userId, String query) {
        return retrieveRelevantDocs(userId, query);
    }

    public String formatDocumentContext(List<Document> docs) {
        return buildDocumentContext(docs);
    }

    public String formatSources(List<Document> docs) {
        return extractSources(docs);
    }

    @Transactional
    public ChatConversation resolveConversation(User user, Long conversationId, String initialQuestion) {
        if (conversationId != null) {
            return conversationRepository.findByIdAndUserId(conversationId, user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        }
        String title = initialQuestion.length() > 50
                ? initialQuestion.substring(0, 50) + "..." : initialQuestion;
        ChatConversation conv = ChatConversation.builder().user(user).title(title).build();
        return conversationRepository.save(conv);
    }

    @Transactional
    public void appendMessage(ChatConversation conversation, ChatMessage.MessageRole role, String content, String sources) {
        ChatMessage msg = ChatMessage.builder()
                .conversation(conversation)
                .role(role)
                .content(content)
                .sources(sources)
                .build();
        conversation.getMessages().add(msg);
        conversationRepository.save(conversation);
    }
}
