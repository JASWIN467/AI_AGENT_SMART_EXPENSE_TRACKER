package com.smartexpense;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.*;
import com.smartexpense.exception.AccessDeniedException;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.rag.RagService;
import com.smartexpense.repository.*;
import com.smartexpense.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SmartExpenseTrackerTests {

    @Mock UserRepository userRepository;
    @Mock IncomeRepository incomeRepository;
    @Mock ExpenseRepository expenseRepository;
    @Mock BudgetRepository budgetRepository;

    @InjectMocks IncomeService incomeService;
    @InjectMocks ExpenseService expenseService;
    @InjectMocks BudgetService budgetService;

    private User user1, user2;

    @BeforeEach
    void setup() {
        user1 = User.builder().id(1L).email("user1@test.com").fullName("User One")
                .password(new BCryptPasswordEncoder().encode("pass")).build();
        user2 = User.builder().id(2L).email("user2@test.com").fullName("User Two")
                .password(new BCryptPasswordEncoder().encode("pass")).build();
    }

    // ---- Income Tests ----

    @Test
    void createIncome_success() {
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        Income saved = Income.builder().id(1L).user(user1).amount(BigDecimal.valueOf(5000))
                .category(Income.IncomeCategory.SALARY).transactionDate(LocalDate.now()).build();
        when(incomeRepository.save(any())).thenReturn(saved);

        IncomeRequest req = new IncomeRequest();
        req.setAmount(BigDecimal.valueOf(5000));
        req.setCategory(Income.IncomeCategory.SALARY);
        req.setTransactionDate(LocalDate.now());

        IncomeResponse response = incomeService.create("user1@test.com", req);
        assertThat(response.getAmount()).isEqualByComparingTo(BigDecimal.valueOf(5000));
    }

    @Test
    void deleteIncome_crossUserAccess_throwsAccessDenied() {
        Income income = Income.builder().id(1L).user(user1).amount(BigDecimal.valueOf(100))
                .category(Income.IncomeCategory.SALARY).transactionDate(LocalDate.now()).build();
        when(userRepository.findByEmail("user2@test.com")).thenReturn(Optional.of(user2));
        when(incomeRepository.findById(1L)).thenReturn(Optional.of(income));

        assertThatThrownBy(() -> incomeService.delete("user2@test.com", 1L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void getIncome_notFound_throwsResourceNotFound() {
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        when(incomeRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> incomeService.delete("user1@test.com", 99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // ---- Expense Tests ----

    @Test
    void createExpense_success() {
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        Expense saved = Expense.builder().id(1L).user(user1).amount(BigDecimal.valueOf(200))
                .category(Expense.ExpenseCategory.FOOD).transactionDate(LocalDate.now()).build();
        when(expenseRepository.save(any())).thenReturn(saved);

        ExpenseRequest req = new ExpenseRequest();
        req.setAmount(BigDecimal.valueOf(200));
        req.setCategory(Expense.ExpenseCategory.FOOD);
        req.setTransactionDate(LocalDate.now());

        ExpenseResponse response = expenseService.create("user1@test.com", req);
        assertThat(response.getCategory()).isEqualTo(Expense.ExpenseCategory.FOOD);
    }

    @Test
    void deleteExpense_crossUserAccess_throwsAccessDenied() {
        Expense expense = Expense.builder().id(1L).user(user1).amount(BigDecimal.valueOf(50))
                .category(Expense.ExpenseCategory.FOOD).transactionDate(LocalDate.now()).build();
        when(userRepository.findByEmail("user2@test.com")).thenReturn(Optional.of(user2));
        when(expenseRepository.findById(1L)).thenReturn(Optional.of(expense));

        assertThatThrownBy(() -> expenseService.delete("user2@test.com", 1L))
                .isInstanceOf(AccessDeniedException.class);
    }

    // ---- Budget Tests ----

    @Test
    void createBudget_duplicateThrowsException() {
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        Budget existing = Budget.builder().id(1L).user(user1)
                .category(Expense.ExpenseCategory.FOOD)
                .limitAmount(BigDecimal.valueOf(500)).month(1).year(2025).build();
        when(budgetRepository.findByUserIdAndCategoryAndMonthAndYear(1L, Expense.ExpenseCategory.FOOD, 1, 2025))
                .thenReturn(Optional.of(existing));

        BudgetRequest req = new BudgetRequest();
        req.setCategory(Expense.ExpenseCategory.FOOD);
        req.setLimitAmount(BigDecimal.valueOf(500));
        req.setMonth(1);
        req.setYear(2025);

        assertThatThrownBy(() -> budgetService.create("user1@test.com", req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void budgetUtilization_calculatedCorrectly() {
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        Budget budget = Budget.builder().id(1L).user(user1)
                .category(Expense.ExpenseCategory.FOOD)
                .limitAmount(BigDecimal.valueOf(1000)).month(1).year(2025).build();
        when(budgetRepository.findByUserIdAndMonthAndYear(1L, 1, 2025)).thenReturn(List.of(budget));
        when(expenseRepository.sumByCategoryAndMonthAndYear(1L, Expense.ExpenseCategory.FOOD, 1, 2025))
                .thenReturn(BigDecimal.valueOf(750));

        List<BudgetResponse> budgets = budgetService.getByMonth("user1@test.com", 1, 2025);
        assertThat(budgets).hasSize(1);
        assertThat(budgets.get(0).getUtilizationPercentage()).isEqualTo(75.0);
        assertThat(budgets.get(0).isExceeded()).isFalse();
    }

    @Test
    void budgetExceeded_flaggedCorrectly() {
        when(userRepository.findByEmail("user1@test.com")).thenReturn(Optional.of(user1));
        Budget budget = Budget.builder().id(1L).user(user1)
                .category(Expense.ExpenseCategory.FOOD)
                .limitAmount(BigDecimal.valueOf(500)).month(1).year(2025).build();
        when(budgetRepository.findByUserIdAndMonthAndYear(1L, 1, 2025)).thenReturn(List.of(budget));
        when(expenseRepository.sumByCategoryAndMonthAndYear(1L, Expense.ExpenseCategory.FOOD, 1, 2025))
                .thenReturn(BigDecimal.valueOf(600));

        List<BudgetResponse> budgets = budgetService.getByMonth("user1@test.com", 1, 2025);
        assertThat(budgets.get(0).isExceeded()).isTrue();
    }
}
