package com.smartexpense.repository;

import com.smartexpense.entity.Income;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    List<Income> findByUserIdOrderByTransactionDateDesc(Long userId);

    List<Income> findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(
            Long userId, LocalDate start, LocalDate end);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i WHERE i.user.id = :userId")
    BigDecimal sumByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i WHERE i.user.id = :userId AND MONTH(i.transactionDate) = :month AND YEAR(i.transactionDate) = :year")
    BigDecimal sumByUserIdAndMonthAndYear(@Param("userId") Long userId, @Param("month") int month, @Param("year") int year);

    @Query("SELECT i.category, SUM(i.amount) FROM Income i WHERE i.user.id = :userId AND YEAR(i.transactionDate) = :year GROUP BY i.category")
    List<Object[]> sumByCategoryAndYear(@Param("userId") Long userId, @Param("year") int year);

    @Query("SELECT MONTH(i.transactionDate), SUM(i.amount) FROM Income i WHERE i.user.id = :userId AND YEAR(i.transactionDate) = :year GROUP BY MONTH(i.transactionDate)")
    List<Object[]> monthlyTotalsByYear(@Param("userId") Long userId, @Param("year") int year);
}
