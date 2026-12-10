package com.smartexpense.analytics;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.User;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.ExpenseRepository;
import com.smartexpense.repository.IncomeRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public DashboardSummary getSummary(String email) {
        User user = getUser(email);
        LocalDate now = LocalDate.now();
        int month = now.getMonthValue();
        int year = now.getYear();

        BigDecimal totalIncome = incomeRepository.sumByUserId(user.getId());
        BigDecimal totalExpenses = expenseRepository.sumByUserId(user.getId());
        BigDecimal monthlyIncome = incomeRepository.sumByUserIdAndMonthAndYear(user.getId(), month, year);
        BigDecimal monthlyExpenses = expenseRepository.sumByUserIdAndMonthAndYear(user.getId(), month, year);

        DashboardSummary summary = new DashboardSummary();
        summary.setTotalIncome(totalIncome);
        summary.setTotalExpenses(totalExpenses);
        summary.setBalance(totalIncome.subtract(totalExpenses));
        summary.setMonthlySavings(monthlyIncome.subtract(monthlyExpenses));
        summary.setMonthlyIncome(monthlyIncome);
        summary.setMonthlyExpenses(monthlyExpenses);
        summary.setTotalTransactions(
                incomeRepository.findByUserIdOrderByTransactionDateDesc(user.getId()).size() +
                expenseRepository.findByUserIdOrderByTransactionDateDesc(user.getId()).size());
        return summary;
    }

    public List<MonthlyTrend> getMonthlyTrends(String email, int year) {
        User user = getUser(email);
        Map<Integer, BigDecimal> incomeMap = toMap(incomeRepository.monthlyTotalsByYear(user.getId(), year));
        Map<Integer, BigDecimal> expenseMap = toMap(expenseRepository.monthlyTotalsByYear(user.getId(), year));

        List<MonthlyTrend> trends = new ArrayList<>();
        for (int m = 1; m <= 12; m++) {
            MonthlyTrend trend = new MonthlyTrend();
            trend.setMonth(m);
            trend.setYear(year);
            trend.setIncome(incomeMap.getOrDefault(m, BigDecimal.ZERO));
            trend.setExpenses(expenseMap.getOrDefault(m, BigDecimal.ZERO));
            trends.add(trend);
        }
        return trends;
    }

    public List<CategoryBreakdown> getCategoryBreakdown(String email, int month, int year) {
        User user = getUser(email);
        List<Object[]> rows = expenseRepository.sumByCategoryForMonth(user.getId(), month, year);
        BigDecimal total = rows.stream()
                .map(r -> (BigDecimal) r[1])
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return rows.stream().map(r -> {
            CategoryBreakdown cb = new CategoryBreakdown();
            cb.setCategory(r[0].toString());
            cb.setAmount((BigDecimal) r[1]);
            cb.setPercentage(total.compareTo(BigDecimal.ZERO) > 0
                    ? ((BigDecimal) r[1]).doubleValue() / total.doubleValue() * 100 : 0);
            return cb;
        }).toList();
    }

    private Map<Integer, BigDecimal> toMap(List<Object[]> rows) {
        Map<Integer, BigDecimal> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put(((Number) row[0]).intValue(), (BigDecimal) row[1]);
        }
        return map;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
