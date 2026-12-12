package com.smartexpense.dto;

import com.smartexpense.entity.Expense;
import com.smartexpense.entity.Income;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

public class Dtos {

    // ---- Auth ----
    @Data
    public static class RegisterRequest {
        @NotBlank String fullName;
        @Email @NotBlank String email;
        @NotBlank @Size(min = 6) String password;
    }

    @Data
    public static class LoginRequest {
        @Email @NotBlank String email;
        @NotBlank String password;
    }

    @Data
    public static class AuthResponse {
        String token;
        UserDto user;
    }

    // ---- User ----
    @Data
    public static class UserDto {
        Long id;
        String fullName;
        String email;
        String currency;
        String theme;
    }

    @Data
    public static class UpdateProfileRequest {
        @NotBlank String fullName;
        String currency;
        String theme;
    }

    // ---- Income ----
    @Data
    public static class IncomeRequest {
        @NotNull @Positive BigDecimal amount;
        @NotNull Income.IncomeCategory category;
        String description;
        @NotNull LocalDate transactionDate;
    }

    @Data
    public static class IncomeResponse {
        Long id;
        BigDecimal amount;
        Income.IncomeCategory category;
        String description;
        LocalDate transactionDate;
        LocalDateTime createdAt;
    }

    // ---- Expense ----
    @Data
    public static class ExpenseRequest {
        @NotNull @Positive BigDecimal amount;
        @NotNull Expense.ExpenseCategory category;
        String description;
        Expense.PaymentMethod paymentMethod;
        @NotNull LocalDate transactionDate;
    }

    @Data
    public static class ExpenseResponse {
        Long id;
        BigDecimal amount;
        Expense.ExpenseCategory category;
        String description;
        Expense.PaymentMethod paymentMethod;
        LocalDate transactionDate;
        LocalDateTime createdAt;
    }

    // ---- Budget ----
    @Data
    public static class BudgetRequest {
        @NotNull Expense.ExpenseCategory category;
        @NotNull @Positive BigDecimal limitAmount;
        @NotNull @Min(1) @Max(12) Integer month;
        @NotNull @Min(2000) Integer year;
    }

    @Data
    public static class BudgetResponse {
        Long id;
        Expense.ExpenseCategory category;
        BigDecimal limitAmount;
        BigDecimal spentAmount;
        BigDecimal remainingAmount;
        double utilizationPercentage;
        int month;
        int year;
        boolean exceeded;
    }

    // ---- Dashboard ----
    @Data
    public static class DashboardSummary {
        BigDecimal totalIncome;
        BigDecimal totalExpenses;
        BigDecimal balance;
        BigDecimal monthlySavings;
        long totalTransactions;
        BigDecimal monthlyIncome;
        BigDecimal monthlyExpenses;
    }

    @Data
    public static class MonthlyTrend {
        int month;
        int year;
        BigDecimal income;
        BigDecimal expenses;
    }

    @Data
    public static class CategoryBreakdown {
        String category;
        BigDecimal amount;
        double percentage;
    }

    // ---- AI Chat ----
    @Data
    public static class ChatRequest {
        @NotBlank String question;
        Long conversationId;
    }

    @Data
    public static class ChatResponse {
        Long conversationId;
        String answer;
        String sources;
        LocalDateTime timestamp;
    }

    // ---- AI Agent ----
    @Data
    public static class PendingActionDto {
        String actionId;
        String actionType;
        String summary;
        Map<String, Object> details;
    }

    @Data
    public static class AgentChatResponse {
        Long conversationId;
        String answer;
        String sources;
        LocalDateTime timestamp;
        PendingActionDto pendingAction;
    }

    @Data
    public static class AgentConfirmRequest {
        @NotBlank String actionId;
        boolean approved;
        Long conversationId;
    }

    // ---- Document ----
    @Data
    public static class DocumentResponse {
        Long id;
        String fileName;
        String fileType;
        Long fileSize;
        String status;
        Integer chunkCount;
        LocalDateTime uploadedAt;
    }

    // ---- API Wrapper ----
    @Data
    public static class ApiResponse<T> {
        boolean success;
        String message;
        T data;

        public static <T> ApiResponse<T> ok(T data) {
            ApiResponse<T> r = new ApiResponse<>();
            r.success = true;
            r.data = data;
            return r;
        }

        public static <T> ApiResponse<T> ok(String message, T data) {
            ApiResponse<T> r = new ApiResponse<>();
            r.success = true;
            r.message = message;
            r.data = data;
            return r;
        }

        public static <T> ApiResponse<T> error(String message) {
            ApiResponse<T> r = new ApiResponse<>();
            r.success = false;
            r.message = message;
            return r;
        }
    }
}
