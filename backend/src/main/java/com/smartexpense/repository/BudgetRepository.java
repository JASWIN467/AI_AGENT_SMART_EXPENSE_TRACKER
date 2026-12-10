package com.smartexpense.repository;

import com.smartexpense.entity.Budget;
import com.smartexpense.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdAndMonthAndYear(Long userId, int month, int year);

    List<Budget> findByUserId(Long userId);

    Optional<Budget> findByUserIdAndCategoryAndMonthAndYear(
            Long userId, Expense.ExpenseCategory category, int month, int year);
}
