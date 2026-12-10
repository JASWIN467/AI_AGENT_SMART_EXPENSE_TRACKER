package com.smartexpense.service;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.Budget;
import com.smartexpense.entity.User;
import com.smartexpense.exception.AccessDeniedException;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.BudgetRepository;
import com.smartexpense.repository.ExpenseRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public BudgetResponse create(String email, BudgetRequest request) {
        User user = getUser(email);
        budgetRepository.findByUserIdAndCategoryAndMonthAndYear(
                user.getId(), request.getCategory(), request.getMonth(), request.getYear())
                .ifPresent(b -> { throw new IllegalArgumentException("Budget already exists for this category and period"); });

        Budget budget = Budget.builder()
                .user(user)
                .category(request.getCategory())
                .limitAmount(request.getLimitAmount())
                .month(request.getMonth())
                .year(request.getYear())
                .build();
        return toDto(budgetRepository.save(budget), user.getId());
    }

    public List<BudgetResponse> getByMonth(String email, int month, int year) {
        User user = getUser(email);
        return budgetRepository.findByUserIdAndMonthAndYear(user.getId(), month, year)
                .stream().map(b -> toDto(b, user.getId())).toList();
    }

    public List<BudgetResponse> getAll(String email) {
        User user = getUser(email);
        return budgetRepository.findByUserId(user.getId())
                .stream().map(b -> toDto(b, user.getId())).toList();
    }

    public BudgetResponse update(String email, Long id, BudgetRequest request) {
        Budget budget = getOwned(email, id);
        budget.setLimitAmount(request.getLimitAmount());
        User user = getUser(email);
        return toDto(budgetRepository.save(budget), user.getId());
    }

    public void delete(String email, Long id) {
        Budget budget = getOwned(email, id);
        budgetRepository.delete(budget);
    }

    private Budget getOwned(String email, Long id) {
        User user = getUser(email);
        Budget budget = budgetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
        if (!budget.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied");
        }
        return budget;
    }

    private BudgetResponse toDto(Budget budget, Long userId) {
        BigDecimal spent = expenseRepository.sumByCategoryAndMonthAndYear(
                userId, budget.getCategory(), budget.getMonth(), budget.getYear());
        BigDecimal limit = budget.getLimitAmount();
        BigDecimal remaining = limit.subtract(spent).max(BigDecimal.ZERO);
        double utilization = limit.compareTo(BigDecimal.ZERO) > 0
                ? spent.divide(limit, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue()
                : 0.0;

        BudgetResponse dto = new BudgetResponse();
        dto.setId(budget.getId());
        dto.setCategory(budget.getCategory());
        dto.setLimitAmount(limit);
        dto.setSpentAmount(spent);
        dto.setRemainingAmount(remaining);
        dto.setUtilizationPercentage(utilization);
        dto.setMonth(budget.getMonth());
        dto.setYear(budget.getYear());
        dto.setExceeded(spent.compareTo(limit) > 0);
        return dto;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
