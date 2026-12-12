package com.smartexpense;

import com.smartexpense.agent.AgentService;
import com.smartexpense.agent.AgentToolContext;
import com.smartexpense.agent.FinancialTools;
import com.smartexpense.agent.PendingActionStore;
import com.smartexpense.analytics.DashboardService;
import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.Expense;
import com.smartexpense.entity.User;
import com.smartexpense.exception.AccessDeniedException;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.rag.RagService;
import com.smartexpense.repository.ExpenseRepository;
import com.smartexpense.repository.IncomeRepository;
import com.smartexpense.repository.UserRepository;
import com.smartexpense.service.BudgetService;
import com.smartexpense.service.ExpenseService;
import com.smartexpense.service.IncomeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AgentTests {

    @Mock ExpenseService expenseService;
    @Mock IncomeService incomeService;
    @Mock BudgetService budgetService;
    @Mock DashboardService dashboardService;
    @Mock RagService ragService;
    @Mock UserRepository userRepository;
    @Mock ExpenseRepository expenseRepository;
    @Mock IncomeRepository incomeRepository;
    @Mock ChatClient chatClient;

    private PendingActionStore pendingActionStore;
    private FinancialTools financialTools;
    private AgentService agentService;

    private User user1;
    private User user2;

    @BeforeEach
    void setup() {
        pendingActionStore = new PendingActionStore();
        financialTools = new FinancialTools(
                expenseService, incomeService, budgetService, dashboardService,
                ragService, userRepository, expenseRepository, incomeRepository, pendingActionStore);
        agentService = new AgentService(
                chatClient, "system prompt", financialTools, ragService,
                userRepository, pendingActionStore, expenseService, incomeService);

        user1 = User.builder().id(1L).email("user1@test.com").fullName("User One").password("pass").build();
        user2 = User.builder().id(2L).email("user2@test.com").fullName("User Two").password("pass").build();
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        AgentToolContext.clear();
    }

    private void authenticateAs(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, null, List.of()));
    }

    @Test
    void toolsRequireAuthenticatedUser() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> financialTools.getMonthlyExpenses(null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void addExpense_stagesPendingActionWithoutImmediateSave() {
        authenticateAs("user1@test.com");
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        AgentToolContext.init();

        Map<String, Object> result = financialTools.addExpense(
                BigDecimal.valueOf(42.50), "FOOD", "Lunch", "CREDIT_CARD", "2026-12-12");

        assertThat(result.get("status")).isEqualTo("CONFIRMATION_REQUIRED");
        assertThat(AgentToolContext.getPendingAction()).isNotNull();
        assertThat(AgentToolContext.getPendingAction().getActionType()).isEqualTo("ADD_EXPENSE");
        verify(expenseService, never()).create(anyString(), any());
    }

    @Test
    void confirmAction_approvedExecutesCreateAndRejectsCrossUser() {
        authenticateAs("user1@test.com");
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        when(userRepository.findByEmail("user2@test.com")).thenReturn(Optional.of(user2));
        AgentToolContext.init();

        Map<String, Object> staged = financialTools.addExpense(
                BigDecimal.valueOf(25.00), "FOOD", "Coffee", "UPI", "2026-12-12");
        String actionId = staged.get("actionId").toString();

        AgentConfirmRequest crossUserReq = new AgentConfirmRequest();
        crossUserReq.setActionId(actionId);
        crossUserReq.setApproved(true);
        assertThatThrownBy(() -> agentService.confirmAction("user2@test.com", crossUserReq))
                .isInstanceOf(ResourceNotFoundException.class);

        ExpenseResponse created = new ExpenseResponse();
        created.setId(10L);
        created.setAmount(BigDecimal.valueOf(25.00));
        created.setCategory(Expense.ExpenseCategory.FOOD);
        created.setTransactionDate(LocalDate.of(2026, 12, 12));
        when(expenseService.create(eq("user1@test.com"), any(ExpenseRequest.class))).thenReturn(created);

        AgentConfirmRequest approveReq = new AgentConfirmRequest();
        approveReq.setActionId(actionId);
        approveReq.setApproved(true);
        AgentChatResponse response = agentService.confirmAction("user1@test.com", approveReq);

        assertThat(response.getAnswer()).contains("Confirmed and saved expense #10");
        verify(expenseService, times(1)).create(eq("user1@test.com"), any(ExpenseRequest.class));
    }

    @Test
    void deleteExpense_crossUserThrowsAccessDenied() {
        authenticateAs("user2@test.com");
        when(userRepository.findByEmail("user2@test.com")).thenReturn(Optional.of(user2));
        Expense expense = Expense.builder().id(5L).user(user1).amount(BigDecimal.TEN)
                .category(Expense.ExpenseCategory.FOOD).transactionDate(LocalDate.now()).build();
        when(expenseRepository.findById(5L)).thenReturn(Optional.of(expense));

        assertThatThrownBy(() -> financialTools.deleteExpense(5L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void searchFinancialDocuments_recordsSourcesInContext() {
        authenticateAs("user1@test.com");
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        List<Document> docs = List.of(new Document("Invoice total $120", Map.of("fileName", "invoice.pdf")));
        when(ragService.searchDocuments("1", "invoice")).thenReturn(docs);
        when(ragService.formatSources(docs)).thenReturn("invoice.pdf");
        when(ragService.formatDocumentContext(docs)).thenReturn("[invoice.pdf]\nInvoice total $120");

        AgentToolContext.init();
        String ctx = financialTools.searchFinancialDocuments("invoice");

        assertThat(ctx).contains("Invoice total $120");
        assertThat(AgentToolContext.getSources()).isEqualTo("invoice.pdf");
    }
}
