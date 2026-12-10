package com.smartexpense.service;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.Expense;
import com.smartexpense.entity.User;
import com.smartexpense.exception.AccessDeniedException;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.ExpenseRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public ExpenseResponse create(String email, ExpenseRequest request) {
        User user = getUser(email);
        Expense expense = Expense.builder()
                .user(user)
                .amount(request.getAmount())
                .category(request.getCategory())
                .description(request.getDescription())
                .paymentMethod(request.getPaymentMethod())
                .transactionDate(request.getTransactionDate())
                .build();
        return toDto(expenseRepository.save(expense));
    }

    public List<ExpenseResponse> getAll(String email, LocalDate start, LocalDate end, Expense.ExpenseCategory category) {
        User user = getUser(email);
        List<Expense> expenses;
        if (category != null) {
            expenses = expenseRepository.findByUserIdAndCategoryOrderByTransactionDateDesc(user.getId(), category);
        } else if (start != null && end != null) {
            expenses = expenseRepository.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(user.getId(), start, end);
        } else {
            expenses = expenseRepository.findByUserIdOrderByTransactionDateDesc(user.getId());
        }
        return expenses.stream().map(this::toDto).toList();
    }

    public ExpenseResponse update(String email, Long id, ExpenseRequest request) {
        Expense expense = getOwned(email, id);
        expense.setAmount(request.getAmount());
        expense.setCategory(request.getCategory());
        expense.setDescription(request.getDescription());
        expense.setPaymentMethod(request.getPaymentMethod());
        expense.setTransactionDate(request.getTransactionDate());
        return toDto(expenseRepository.save(expense));
    }

    public void delete(String email, Long id) {
        Expense expense = getOwned(email, id);
        expenseRepository.delete(expense);
    }

    private Expense getOwned(String email, Long id) {
        User user = getUser(email);
        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));
        if (!expense.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied");
        }
        return expense;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public ExpenseResponse toDto(Expense expense) {
        ExpenseResponse dto = new ExpenseResponse();
        dto.setId(expense.getId());
        dto.setAmount(expense.getAmount());
        dto.setCategory(expense.getCategory());
        dto.setDescription(expense.getDescription());
        dto.setPaymentMethod(expense.getPaymentMethod());
        dto.setTransactionDate(expense.getTransactionDate());
        dto.setCreatedAt(expense.getCreatedAt());
        return dto;
    }
}
