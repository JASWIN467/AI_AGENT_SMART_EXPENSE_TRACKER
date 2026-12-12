package com.smartexpense.agent;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.ChatConversation;
import com.smartexpense.entity.ChatMessage;
import com.smartexpense.entity.User;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.rag.RagService;
import com.smartexpense.repository.UserRepository;
import com.smartexpense.service.ExpenseService;
import com.smartexpense.service.IncomeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class AgentService {

    private static final int MAX_HISTORY_MESSAGES = 10;

    private final ChatClient chatClient;
    private final String agentSystemPrompt;
    private final FinancialTools financialTools;
    private final RagService ragService;
    private final UserRepository userRepository;
    private final PendingActionStore pendingActionStore;
    private final ExpenseService expenseService;
    private final IncomeService incomeService;

    @Transactional
    public AgentChatResponse chat(String email, ChatRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        ChatConversation conversation = ragService.resolveConversation(
                user, request.getConversationId(), request.getQuestion());

        List<Message> history = buildRecentHistory(conversation);

        ragService.appendMessage(conversation, ChatMessage.MessageRole.USER, request.getQuestion(), null);

        String answer;
        String sources;
        PendingActionDto pendingAction;

        AgentToolContext.init();
        try {
            answer = callAgentLlm(history, request.getQuestion());
            sources = AgentToolContext.getSources();
            pendingAction = AgentToolContext.getPendingAction();
        } finally {
            AgentToolContext.clear();
        }

        ragService.appendMessage(conversation, ChatMessage.MessageRole.ASSISTANT, answer, sources);

        AgentChatResponse response = new AgentChatResponse();
        response.setConversationId(conversation.getId());
        response.setAnswer(answer);
        response.setSources(sources);
        response.setTimestamp(LocalDateTime.now());
        response.setPendingAction(pendingAction);
        return response;
    }

    @Transactional
    public AgentChatResponse confirmAction(String email, AgentConfirmRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        PendingActionStore.PendingAction action = pendingActionStore.consume(request.getActionId(), email)
                .orElseThrow(() -> new ResourceNotFoundException("Pending action not found, unauthorized, or expired"));

        String outcomeMessage;
        if (!request.isApproved()) {
            outcomeMessage = "Action cancelled: " + action.getSummary() + ". No changes were made.";
        } else {
            outcomeMessage = executeApprovedAction(email, action);
        }

        Long convId = request.getConversationId();
        if (convId != null) {
            ChatConversation conversation = ragService.resolveConversation(user, convId, outcomeMessage);
            ragService.appendMessage(conversation, ChatMessage.MessageRole.ASSISTANT, outcomeMessage, null);
            convId = conversation.getId();
        }

        AgentChatResponse response = new AgentChatResponse();
        response.setConversationId(convId);
        response.setAnswer(outcomeMessage);
        response.setSources("");
        response.setTimestamp(LocalDateTime.now());
        return response;
    }

    public List<ChatConversation> getHistory(String email) {
        return ragService.getHistory(email);
    }

    private String executeApprovedAction(String email, PendingActionStore.PendingAction action) {
        return switch (action.getActionType()) {
            case ADD_EXPENSE -> {
                ExpenseResponse created = expenseService.create(email, action.getExpenseRequest());
                yield String.format("Confirmed and saved expense #%d: $%s in %s on %s.",
                        created.getId(), created.getAmount(), created.getCategory(), created.getTransactionDate());
            }
            case ADD_INCOME -> {
                IncomeResponse created = incomeService.create(email, action.getIncomeRequest());
                yield String.format("Confirmed and saved income #%d: $%s in %s on %s.",
                        created.getId(), created.getAmount(), created.getCategory(), created.getTransactionDate());
            }
            case UPDATE_EXPENSE -> {
                ExpenseResponse updated = expenseService.update(email, action.getTargetId(), action.getExpenseRequest());
                yield String.format("Confirmed and updated expense #%d: $%s in %s on %s.",
                        updated.getId(), updated.getAmount(), updated.getCategory(), updated.getTransactionDate());
            }
            case DELETE_EXPENSE -> {
                expenseService.delete(email, action.getTargetId());
                yield String.format("Confirmed and deleted expense #%d.", action.getTargetId());
            }
        };
    }

    private List<Message> buildRecentHistory(ChatConversation conversation) {
        List<ChatMessage> messages = conversation.getMessages();
        int fromIndex = Math.max(0, messages.size() - MAX_HISTORY_MESSAGES);
        return messages.subList(fromIndex, messages.size()).stream()
                .<Message>map(m -> m.getRole() == ChatMessage.MessageRole.USER
                        ? new UserMessage(m.getContent())
                        : new AssistantMessage(m.getContent()))
                .toList();
    }

    private String callAgentLlm(List<Message> history, String question) {
        try {
            var spec = chatClient.prompt()
                    .system(agentSystemPrompt);
            if (!history.isEmpty()) {
                spec = spec.messages(history);
            }
            String content = spec
                    .user(question)
                    .tools(financialTools)
                    .call()
                    .content();
            return (content != null && !content.isBlank())
                    ? content
                    : "I could not generate a response. Please try rephrasing your request.";
        } catch (Exception e) {
            log.error("Agent LLM execution failed: {}", e.getMessage(), e);
            return "I encountered an error while processing your request. Please try again.";
        }
    }
}
