package com.smartexpense.service;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.Income;
import com.smartexpense.entity.User;
import com.smartexpense.exception.AccessDeniedException;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.IncomeRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class IncomeService {

    private final IncomeRepository incomeRepository;
    private final UserRepository userRepository;

    public IncomeResponse create(String email, IncomeRequest request) {
        User user = getUser(email);
        Income income = Income.builder()
                .user(user)
                .amount(request.getAmount())
                .category(request.getCategory())
                .description(request.getDescription())
                .transactionDate(request.getTransactionDate())
                .build();
        return toDto(incomeRepository.save(income));
    }

    public List<IncomeResponse> getAll(String email, LocalDate start, LocalDate end) {
        User user = getUser(email);
        List<Income> incomes = (start != null && end != null)
                ? incomeRepository.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(user.getId(), start, end)
                : incomeRepository.findByUserIdOrderByTransactionDateDesc(user.getId());
        return incomes.stream().map(this::toDto).toList();
    }

    public IncomeResponse update(String email, Long id, IncomeRequest request) {
        Income income = getOwned(email, id);
        income.setAmount(request.getAmount());
        income.setCategory(request.getCategory());
        income.setDescription(request.getDescription());
        income.setTransactionDate(request.getTransactionDate());
        return toDto(incomeRepository.save(income));
    }

    public void delete(String email, Long id) {
        Income income = getOwned(email, id);
        incomeRepository.delete(income);
    }

    private Income getOwned(String email, Long id) {
        User user = getUser(email);
        Income income = incomeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Income not found"));
        if (!income.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Access denied");
        }
        return income;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private IncomeResponse toDto(Income income) {
        IncomeResponse dto = new IncomeResponse();
        dto.setId(income.getId());
        dto.setAmount(income.getAmount());
        dto.setCategory(income.getCategory());
        dto.setDescription(income.getDescription());
        dto.setTransactionDate(income.getTransactionDate());
        dto.setCreatedAt(income.getCreatedAt());
        return dto;
    }
}
