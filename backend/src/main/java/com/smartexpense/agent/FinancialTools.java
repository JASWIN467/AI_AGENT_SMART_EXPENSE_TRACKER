package com.smartexpense.agent;

import com.smartexpense.analytics.DashboardService;
import com.smartexpense.dto.Dtos.*;
import com.smartexpense.entity.Expense;
import com.smartexpense.entity.Income;
import com.smartexpense.entity.User;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.rag.RagService;
import com.smartexpense.repository.ExpenseRepository;
import com.smartexpense.repository.IncomeRepository;
import com.smartexpense.repository.UserRepository;
import com.smartexpense.service.BudgetService;
import com.smartexpense.service.ExpenseService;
import com.smartexpense.service.IncomeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class FinancialTools {

    private final ExpenseService expenseService;
    private final IncomeService incomeService;
    private final BudgetService budgetService;
    private final DashboardService dashboardService;
    private final RagService ragService;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final IncomeRepository incomeRepository;
    private final PendingActionStore pendingActionStore;

    // ---- Analysis & Reporting Tools ----

    @Tool(description = "Get total expenses and recent expense items for a given month and year. Defaults to the current month and year if omitted.")
    public Map<String, Object> getMonthlyExpenses(
            @ToolParam(required = false, description = "Month number (1-12)") Integer month,
            @ToolParam(required = false, description = "Year (e.g. 2026)") Integer year) {
        User user = getAuthenticatedUser();
        YearMonth ym = resolveYearMonth(month, year);
        BigDecimal total = expenseRepository.sumByUserIdAndMonthAndYear(user.getId(), ym.getMonthValue(), ym.getYear());
        List<ExpenseResponse> items = expenseService.getAll(user.getEmail(), ym.atDay(1), ym.atEndOfMonth(), null);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("month", ym.getMonthValue());
        result.put("year", ym.getYear());
        result.put("totalExpenses", total);
        result.put("transactionCount", items.size());
        result.put("expenses", items.stream().limit(20).toList());
        return result;
    }

    @Tool(description = "Get category-wise expense breakdown with amounts and percentages for a given month and year.")
    public Map<String, Object> getExpenseBreakdown(
            @ToolParam(required = false, description = "Month number (1-12)") Integer month,
            @ToolParam(required = false, description = "Year (e.g. 2026)") Integer year) {
        User user = getAuthenticatedUser();
        YearMonth ym = resolveYearMonth(month, year);
        List<CategoryBreakdown> breakdown = dashboardService.getCategoryBreakdown(
                user.getEmail(), ym.getMonthValue(), ym.getYear());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("month", ym.getMonthValue());
        result.put("year", ym.getYear());
        result.put("categories", breakdown);
        result.put("highestCategory", breakdown.isEmpty() ? null : breakdown.get(0));
        return result;
    }

    @Tool(description = "Get total income and income records for a given month and year. Defaults to the current month and year if omitted.")
    public Map<String, Object> getMonthlyIncome(
            @ToolParam(required = false, description = "Month number (1-12)") Integer month,
            @ToolParam(required = false, description = "Year (e.g. 2026)") Integer year) {
        User user = getAuthenticatedUser();
        YearMonth ym = resolveYearMonth(month, year);
        BigDecimal total = incomeRepository.sumByUserIdAndMonthAndYear(user.getId(), ym.getMonthValue(), ym.getYear());
        List<IncomeResponse> items = incomeService.getAll(user.getEmail(), ym.atDay(1), ym.atEndOfMonth());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("month", ym.getMonthValue());
        result.put("year", ym.getYear());
        result.put("totalIncome", total);
        result.put("transactionCount", items.size());
        result.put("incomes", items.stream().limit(20).toList());
        return result;
    }

    @Tool(description = "Check budgets for a given month and year, including spent amounts, remaining amounts, utilization percentage, exceeded budgets, and near-limit alerts (>=80%).")
    public Map<String, Object> checkBudget(
            @ToolParam(required = false, description = "Month number (1-12)") Integer month,
            @ToolParam(required = false, description = "Year (e.g. 2026)") Integer year) {
        User user = getAuthenticatedUser();
        YearMonth ym = resolveYearMonth(month, year);
        List<BudgetResponse> budgets = budgetService.getByMonth(user.getEmail(), ym.getMonthValue(), ym.getYear());

        List<BudgetResponse> exceeded = budgets.stream().filter(BudgetResponse::isExceeded).toList();
        List<BudgetResponse> nearLimit = budgets.stream()
                .filter(b -> !b.isExceeded() && b.getUtilizationPercentage() >= 80.0)
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("month", ym.getMonthValue());
        result.put("year", ym.getYear());
        result.put("budgets", budgets);
        result.put("exceededCount", exceeded.size());
        result.put("nearLimitCount", nearLimit.size());
        result.put("exceededBudgets", exceeded);
        result.put("nearLimitBudgets", nearLimit);
        return result;
    }

    @Tool(description = "Compare expenses and income between the specified month and the previous month, including category-level changes and unusual spending spikes.")
    public Map<String, Object> compareMonthlyExpenses(
            @ToolParam(required = false, description = "Target month number (1-12)") Integer month,
            @ToolParam(required = false, description = "Target year (e.g. 2026)") Integer year) {
        User user = getAuthenticatedUser();
        YearMonth current = resolveYearMonth(month, year);
        YearMonth previous = current.minusMonths(1);

        BigDecimal currExp = expenseRepository.sumByUserIdAndMonthAndYear(user.getId(), current.getMonthValue(), current.getYear());
        BigDecimal prevExp = expenseRepository.sumByUserIdAndMonthAndYear(user.getId(), previous.getMonthValue(), previous.getYear());
        BigDecimal currInc = incomeRepository.sumByUserIdAndMonthAndYear(user.getId(), current.getMonthValue(), current.getYear());
        BigDecimal prevInc = incomeRepository.sumByUserIdAndMonthAndYear(user.getId(), previous.getMonthValue(), previous.getYear());

        Map<String, BigDecimal> currByCat = toCategoryMap(
                expenseRepository.sumByCategoryForMonth(user.getId(), current.getMonthValue(), current.getYear()));
        Map<String, BigDecimal> prevByCat = toCategoryMap(
                expenseRepository.sumByCategoryForMonth(user.getId(), previous.getMonthValue(), previous.getYear()));

        Set<String> allCategories = new TreeSet<>();
        allCategories.addAll(currByCat.keySet());
        allCategories.addAll(prevByCat.keySet());

        List<Map<String, Object>> categoryComparisons = new ArrayList<>();
        List<String> unusualPatterns = new ArrayList<>();
        for (String cat : allCategories) {
            BigDecimal c = currByCat.getOrDefault(cat, BigDecimal.ZERO);
            BigDecimal p = prevByCat.getOrDefault(cat, BigDecimal.ZERO);
            BigDecimal diff = c.subtract(p);
            double pctChange = p.compareTo(BigDecimal.ZERO) > 0
                    ? diff.divide(p, 4, RoundingMode.HALF_UP).multiply(BigDecimal.valueOf(100)).doubleValue()
                    : (c.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category", cat);
            row.put("currentMonth", c);
            row.put("previousMonth", p);
            row.put("difference", diff);
            row.put("percentageChange", pctChange);
            categoryComparisons.add(row);

            if (diff.compareTo(BigDecimal.ZERO) > 0 && (pctChange >= 50.0 || diff.compareTo(BigDecimal.valueOf(100)) >= 0)) {
                unusualPatterns.add(cat + " increased by $" + diff + " (" + String.format("%.1f", pctChange) + "%)");
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("currentPeriod", current.toString());
        result.put("previousPeriod", previous.toString());
        result.put("currentExpenses", currExp);
        result.put("previousExpenses", prevExp);
        result.put("expenseDifference", currExp.subtract(prevExp));
        result.put("currentIncome", currInc);
        result.put("previousIncome", prevInc);
        result.put("categoryComparisons", categoryComparisons);
        result.put("unusualSpendingPatterns", unusualPatterns);
        return result;
    }

    @Tool(description = "Retrieve transaction history (expenses, income, or both) optionally filtered by date range (YYYY-MM-DD) and expense category.")
    public Map<String, Object> getTransactionHistory(
            @ToolParam(required = false, description = "Type: EXPENSE, INCOME, or ALL (default ALL)") String type,
            @ToolParam(required = false, description = "Start date in YYYY-MM-DD format") String startDate,
            @ToolParam(required = false, description = "End date in YYYY-MM-DD format") String endDate,
            @ToolParam(required = false, description = "Expense category filter (FOOD, TRANSPORTATION, SHOPPING, EDUCATION, HEALTHCARE, ENTERTAINMENT, BILLS, RENT, TRAVEL, OTHER)") String category) {
        User user = getAuthenticatedUser();
        LocalDate start = parseOptionalDate(startDate);
        LocalDate end = parseOptionalDate(endDate);
        String normalizedType = (type == null || type.isBlank()) ? "ALL" : type.trim().toUpperCase();

        Map<String, Object> result = new LinkedHashMap<>();
        if ("EXPENSE".equals(normalizedType) || "ALL".equals(normalizedType)) {
            Expense.ExpenseCategory cat = (category != null && !category.isBlank())
                    ? parseExpenseCategory(category) : null;
            List<ExpenseResponse> expenses = expenseService.getAll(user.getEmail(), start, end, cat);
            result.put("expenses", expenses.stream().limit(25).toList());
        }
        if ("INCOME".equals(normalizedType) || "ALL".equals(normalizedType)) {
            List<IncomeResponse> incomes = incomeService.getAll(user.getEmail(), start, end);
            result.put("incomes", incomes.stream().limit(25).toList());
        }
        return result;
    }

    @Tool(description = "Generate a comprehensive financial report for a given month and year including income, expenses, savings, category breakdown, and budget status.")
    public Map<String, Object> generateFinancialReport(
            @ToolParam(required = false, description = "Month number (1-12)") Integer month,
            @ToolParam(required = false, description = "Year (e.g. 2026)") Integer year) {
        User user = getAuthenticatedUser();
        YearMonth ym = resolveYearMonth(month, year);

        DashboardSummary summary = dashboardService.getSummary(user.getEmail());
        BigDecimal monthIncome = incomeRepository.sumByUserIdAndMonthAndYear(user.getId(), ym.getMonthValue(), ym.getYear());
        BigDecimal monthExpenses = expenseRepository.sumByUserIdAndMonthAndYear(user.getId(), ym.getMonthValue(), ym.getYear());
        List<CategoryBreakdown> breakdown = dashboardService.getCategoryBreakdown(user.getEmail(), ym.getMonthValue(), ym.getYear());
        List<BudgetResponse> budgets = budgetService.getByMonth(user.getEmail(), ym.getMonthValue(), ym.getYear());

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("period", ym.toString());
        report.put("monthlyIncome", monthIncome);
        report.put("monthlyExpenses", monthExpenses);
        report.put("monthlySavings", monthIncome.subtract(monthExpenses));
        report.put("allTimeBalance", summary.getBalance());
        report.put("categoryBreakdown", breakdown);
        report.put("budgets", budgets);
        return report;
    }

    // ---- RAG Document Retrieval Tool ----

    @Tool(description = "Search the user's uploaded financial documents (PDFs, receipts, bank statements, CSVs, DOCX) using semantic vector search.")
    public String searchFinancialDocuments(
            @ToolParam(description = "Natural language search query for uploaded financial documents") String query) {
        User user = getAuthenticatedUser();
        List<Document> docs = ragService.searchDocuments(user.getId().toString(), query);
        if (docs.isEmpty()) {
            return "No relevant excerpts found in uploaded documents.";
        }
        String sources = ragService.formatSources(docs);
        AgentToolContext.addSources(sources);
        return ragService.formatDocumentContext(docs);
    }

    // ---- Transaction Write Tools (Backend-Enforced Confirmation) ----

    @Tool(description = "Stage a new expense for user confirmation. Does NOT save immediately; returns a confirmation request that the user must approve.")
    public Map<String, Object> addExpense(
            @ToolParam(description = "Positive expense amount") BigDecimal amount,
            @ToolParam(description = "Category: FOOD, TRANSPORTATION, SHOPPING, EDUCATION, HEALTHCARE, ENTERTAINMENT, BILLS, RENT, TRAVEL, OTHER") String category,
            @ToolParam(required = false, description = "Short description of the expense") String description,
            @ToolParam(required = false, description = "Payment method: CASH, CREDIT_CARD, DEBIT_CARD, BANK_TRANSFER, UPI, OTHER") String paymentMethod,
            @ToolParam(required = false, description = "Transaction date in YYYY-MM-DD format (defaults to today)") String transactionDate) {
        User user = getAuthenticatedUser();
        validatePositiveAmount(amount);
        Expense.ExpenseCategory parsedCategory = parseExpenseCategory(category);
        Expense.PaymentMethod parsedMethod = (paymentMethod == null || paymentMethod.isBlank())
                ? Expense.PaymentMethod.OTHER : parsePaymentMethod(paymentMethod);
        LocalDate date = parseDateOrToday(transactionDate);

        ExpenseRequest req = new ExpenseRequest();
        req.setAmount(amount);
        req.setCategory(parsedCategory);
        req.setDescription(description);
        req.setPaymentMethod(parsedMethod);
        req.setTransactionDate(date);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("amount", amount);
        details.put("category", parsedCategory.name());
        details.put("description", description != null ? description : "");
        details.put("paymentMethod", parsedMethod.name());
        details.put("transactionDate", date.toString());

        String summary = String.format("Add expense of $%s in %s on %s", amount, parsedCategory.name(), date);
        PendingActionStore.PendingAction action = pendingActionStore.stage(
                PendingActionStore.PendingAction.builder()
                        .userEmail(user.getEmail())
                        .actionType(PendingActionStore.ActionType.ADD_EXPENSE)
                        .summary(summary)
                        .details(details)
                        .expenseRequest(req));

        return recordPendingAction(action);
    }

    @Tool(description = "Stage a new income record for user confirmation. Does NOT save immediately; returns a confirmation request that the user must approve.")
    public Map<String, Object> addIncome(
            @ToolParam(description = "Positive income amount") BigDecimal amount,
            @ToolParam(description = "Category: SALARY, FREELANCING, BUSINESS, INVESTMENTS, OTHER") String category,
            @ToolParam(required = false, description = "Short description of the income") String description,
            @ToolParam(required = false, description = "Transaction date in YYYY-MM-DD format (defaults to today)") String transactionDate) {
        User user = getAuthenticatedUser();
        validatePositiveAmount(amount);
        Income.IncomeCategory parsedCategory = parseIncomeCategory(category);
        LocalDate date = parseDateOrToday(transactionDate);

        IncomeRequest req = new IncomeRequest();
        req.setAmount(amount);
        req.setCategory(parsedCategory);
        req.setDescription(description);
        req.setTransactionDate(date);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("amount", amount);
        details.put("category", parsedCategory.name());
        details.put("description", description != null ? description : "");
        details.put("transactionDate", date.toString());

        String summary = String.format("Add income of $%s in %s on %s", amount, parsedCategory.name(), date);
        PendingActionStore.PendingAction action = pendingActionStore.stage(
                PendingActionStore.PendingAction.builder()
                        .userEmail(user.getEmail())
                        .actionType(PendingActionStore.ActionType.ADD_INCOME)
                        .summary(summary)
                        .details(details)
                        .incomeRequest(req));

        return recordPendingAction(action);
    }

    @Tool(description = "Stage an update to an existing expense owned by the user for confirmation. Does NOT modify immediately.")
    public Map<String, Object> updateExpense(
            @ToolParam(description = "ID of the expense to update") Long expenseId,
            @ToolParam(description = "Updated positive expense amount") BigDecimal amount,
            @ToolParam(description = "Category: FOOD, TRANSPORTATION, SHOPPING, EDUCATION, HEALTHCARE, ENTERTAINMENT, BILLS, RENT, TRAVEL, OTHER") String category,
            @ToolParam(required = false, description = "Updated description") String description,
            @ToolParam(required = false, description = "Payment method: CASH, CREDIT_CARD, DEBIT_CARD, BANK_TRANSFER, UPI, OTHER") String paymentMethod,
            @ToolParam(required = false, description = "Updated date in YYYY-MM-DD format") String transactionDate) {
        User user = getAuthenticatedUser();
        Expense existing = getOwnedExpense(user, expenseId);
        validatePositiveAmount(amount);
        Expense.ExpenseCategory parsedCategory = parseExpenseCategory(category);
        Expense.PaymentMethod parsedMethod = (paymentMethod == null || paymentMethod.isBlank())
                ? (existing.getPaymentMethod() != null ? existing.getPaymentMethod() : Expense.PaymentMethod.OTHER)
                : parsePaymentMethod(paymentMethod);
        LocalDate date = (transactionDate == null || transactionDate.isBlank())
                ? existing.getTransactionDate() : parseDateOrToday(transactionDate);

        ExpenseRequest req = new ExpenseRequest();
        req.setAmount(amount);
        req.setCategory(parsedCategory);
        req.setDescription(description != null ? description : existing.getDescription());
        req.setPaymentMethod(parsedMethod);
        req.setTransactionDate(date);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("expenseId", expenseId);
        details.put("amount", amount);
        details.put("category", parsedCategory.name());
        details.put("description", req.getDescription() != null ? req.getDescription() : "");
        details.put("paymentMethod", parsedMethod.name());
        details.put("transactionDate", date.toString());

        String summary = String.format("Update expense #%d to $%s (%s on %s)", expenseId, amount, parsedCategory.name(), date);
        PendingActionStore.PendingAction action = pendingActionStore.stage(
                PendingActionStore.PendingAction.builder()
                        .userEmail(user.getEmail())
                        .actionType(PendingActionStore.ActionType.UPDATE_EXPENSE)
                        .targetId(expenseId)
                        .summary(summary)
                        .details(details)
                        .expenseRequest(req));

        return recordPendingAction(action);
    }

    @Tool(description = "Stage deletion of an existing expense owned by the user for confirmation. Does NOT delete immediately.")
    public Map<String, Object> deleteExpense(
            @ToolParam(description = "ID of the expense to delete") Long expenseId) {
        User user = getAuthenticatedUser();
        Expense existing = getOwnedExpense(user, expenseId);

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("expenseId", expenseId);
        details.put("amount", existing.getAmount());
        details.put("category", existing.getCategory().name());
        details.put("description", existing.getDescription() != null ? existing.getDescription() : "");
        details.put("transactionDate", existing.getTransactionDate().toString());

        String summary = String.format("Delete expense #%d ($%s, %s on %s)",
                expenseId, existing.getAmount(), existing.getCategory().name(), existing.getTransactionDate());
        PendingActionStore.PendingAction action = pendingActionStore.stage(
                PendingActionStore.PendingAction.builder()
                        .userEmail(user.getEmail())
                        .actionType(PendingActionStore.ActionType.DELETE_EXPENSE)
                        .targetId(expenseId)
                        .summary(summary)
                        .details(details));

        return recordPendingAction(action);
    }

    // ---- Internal Security & Validation Helpers ----

    private User getAuthenticatedUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            throw new IllegalStateException("Authenticated user required");
        }
        return userRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Expense getOwnedExpense(User user, Long expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense not found with id: " + expenseId));
        if (!expense.getUser().getId().equals(user.getId())) {
            throw new com.smartexpense.exception.AccessDeniedException("Access denied to expense #" + expenseId);
        }
        return expense;
    }

    private YearMonth resolveYearMonth(Integer month, Integer year) {
        LocalDate now = LocalDate.now();
        int m = (month != null && month >= 1 && month <= 12) ? month : now.getMonthValue();
        int y = (year != null && year >= 2000) ? year : now.getYear();
        return YearMonth.of(y, m);
    }

    private void validatePositiveAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }
    }

    private Expense.ExpenseCategory parseExpenseCategory(String category) {
        try {
            return Expense.ExpenseCategory.valueOf(category.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid expense category: " + category
                    + ". Allowed: " + Arrays.toString(Expense.ExpenseCategory.values()));
        }
    }

    private Expense.PaymentMethod parsePaymentMethod(String method) {
        try {
            return Expense.PaymentMethod.valueOf(method.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid payment method: " + method
                    + ". Allowed: " + Arrays.toString(Expense.PaymentMethod.values()));
        }
    }

    private Income.IncomeCategory parseIncomeCategory(String category) {
        try {
            return Income.IncomeCategory.valueOf(category.trim().toUpperCase());
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid income category: " + category
                    + ". Allowed: " + Arrays.toString(Income.IncomeCategory.values()));
        }
    }

    private LocalDate parseDateOrToday(String dateStr) {
        if (dateStr == null || dateStr.isBlank()) {
            return LocalDate.now();
        }
        return LocalDate.parse(dateStr.trim());
    }

    private LocalDate parseOptionalDate(String dateStr) {
        return (dateStr == null || dateStr.isBlank()) ? null : LocalDate.parse(dateStr.trim());
    }

    private Map<String, BigDecimal> toCategoryMap(List<Object[]> rows) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put(row[0].toString(), (BigDecimal) row[1]);
        }
        return map;
    }

    private Map<String, Object> recordPendingAction(PendingActionStore.PendingAction action) {
        PendingActionDto dto = new PendingActionDto();
        dto.setActionId(action.getActionId());
        dto.setActionType(action.getActionType().name());
        dto.setSummary(action.getSummary());
        dto.setDetails(action.getDetails());
        AgentToolContext.setPendingAction(dto);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "CONFIRMATION_REQUIRED");
        response.put("actionId", action.getActionId());
        response.put("actionType", action.getActionType().name());
        response.put("summary", action.getSummary());
        response.put("details", action.getDetails());
        response.put("message", "Action staged for user confirmation. Do not assume it is saved until the user confirms.");
        return response;
    }
}
