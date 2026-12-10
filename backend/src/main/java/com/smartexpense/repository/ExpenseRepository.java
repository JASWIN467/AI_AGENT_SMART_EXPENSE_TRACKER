package com.smartexpense.repository;

import com.smartexpense.entity.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    List<Expense> findByUserIdOrderByTransactionDateDesc(Long userId);

    List<Expense> findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(
            Long userId, LocalDate start, LocalDate end);

    List<Expense> findByUserIdAndCategoryOrderByTransactionDateDesc(
            Long userId, Expense.ExpenseCategory category);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.user.id = :userId")
    BigDecimal sumByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.user.id = :userId AND MONTH(e.transactionDate) = :month AND YEAR(e.transactionDate) = :year")
    BigDecimal sumByUserIdAndMonthAndYear(@Param("userId") Long userId, @Param("month") int month, @Param("year") int year);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM Expense e WHERE e.user.id = :userId AND e.category = :category AND MONTH(e.transactionDate) = :month AND YEAR(e.transactionDate) = :year")
    BigDecimal sumByCategoryAndMonthAndYear(@Param("userId") Long userId,
                                            @Param("category") Expense.ExpenseCategory category,
                                            @Param("month") int month,
                                            @Param("year") int year);

    @Query("SELECT e.category, SUM(e.amount) FROM Expense e WHERE e.user.id = :userId AND MONTH(e.transactionDate) = :month AND YEAR(e.transactionDate) = :year GROUP BY e.category ORDER BY SUM(e.amount) DESC")
    List<Object[]> sumByCategoryForMonth(@Param("userId") Long userId, @Param("month") int month, @Param("year") int year);

    @Query("SELECT MONTH(e.transactionDate), SUM(e.amount) FROM Expense e WHERE e.user.id = :userId AND YEAR(e.transactionDate) = :year GROUP BY MONTH(e.transactionDate)")
    List<Object[]> monthlyTotalsByYear(@Param("userId") Long userId, @Param("year") int year);

    @Query("SELECT e.category, SUM(e.amount) FROM Expense e WHERE e.user.id = :userId AND YEAR(e.transactionDate) = :year GROUP BY e.category ORDER BY SUM(e.amount) DESC")
    List<Object[]> sumByCategoryAndYear(@Param("userId") Long userId, @Param("year") int year);

    @Query("SELECT WEEK(e.transactionDate), SUM(e.amount) FROM Expense e WHERE e.user.id = :userId AND e.transactionDate >= :startDate GROUP BY WEEK(e.transactionDate)")
    List<Object[]> weeklyTotals(@Param("userId") Long userId, @Param("startDate") LocalDate startDate);
}
