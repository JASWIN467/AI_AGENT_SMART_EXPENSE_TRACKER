package com.smartexpense.service;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.smartexpense.entity.Expense;
import com.smartexpense.entity.Income;
import com.smartexpense.entity.User;
import com.smartexpense.exception.ResourceNotFoundException;
import com.smartexpense.repository.ExpenseRepository;
import com.smartexpense.repository.IncomeRepository;
import com.smartexpense.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public byte[] exportCsv(String email, int month, int year) {
        User user = getUser(email);
        List<Income> incomes = incomeRepository.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(
                user.getId(), LocalDate.of(year, month, 1), LocalDate.of(year, month, 1).withDayOfMonth(
                        LocalDate.of(year, month, 1).lengthOfMonth()));
        List<Expense> expenses = expenseRepository.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(
                user.getId(), LocalDate.of(year, month, 1), LocalDate.of(year, month, 1).withDayOfMonth(
                        LocalDate.of(year, month, 1).lengthOfMonth()));

        StringBuilder csv = new StringBuilder();
        csv.append("Type,Date,Category,Amount,Description,Payment Method\n");
        incomes.forEach(i -> csv.append("INCOME,").append(i.getTransactionDate()).append(",")
                .append(i.getCategory()).append(",").append(i.getAmount()).append(",")
                .append(i.getDescription() != null ? i.getDescription() : "").append(",\n"));
        expenses.forEach(e -> csv.append("EXPENSE,").append(e.getTransactionDate()).append(",")
                .append(e.getCategory()).append(",").append(e.getAmount()).append(",")
                .append(e.getDescription() != null ? e.getDescription() : "").append(",")
                .append(e.getPaymentMethod() != null ? e.getPaymentMethod() : "").append("\n"));
        return csv.toString().getBytes();
    }

    public byte[] exportPdf(String email, int month, int year) {
        User user = getUser(email);
        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.withDayOfMonth(start.lengthOfMonth());

        List<Income> incomes = incomeRepository.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(
                user.getId(), start, end);
        List<Expense> expenses = expenseRepository.findByUserIdAndTransactionDateBetweenOrderByTransactionDateDesc(
                user.getId(), start, end);

        BigDecimal totalIncome = incomes.stream().map(Income::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalExpenses = expenses.stream().map(Expense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter writer = new PdfWriter(baos);
        PdfDocument pdf = new PdfDocument(writer);
        Document doc = new Document(pdf);

        doc.add(new Paragraph("Financial Report - " + start.getMonth() + " " + year).setBold().setFontSize(18));
        doc.add(new Paragraph("User: " + user.getFullName()));
        doc.add(new Paragraph("Total Income: $" + totalIncome));
        doc.add(new Paragraph("Total Expenses: $" + totalExpenses));
        doc.add(new Paragraph("Net Savings: $" + totalIncome.subtract(totalExpenses)));
        doc.add(new Paragraph("\nINCOME TRANSACTIONS").setBold());

        Table incomeTable = new Table(4);
        incomeTable.addCell("Date"); incomeTable.addCell("Category");
        incomeTable.addCell("Amount"); incomeTable.addCell("Description");
        incomes.forEach(i -> {
            incomeTable.addCell(i.getTransactionDate().toString());
            incomeTable.addCell(i.getCategory().toString());
            incomeTable.addCell("$" + i.getAmount());
            incomeTable.addCell(i.getDescription() != null ? i.getDescription() : "");
        });
        doc.add(incomeTable);

        doc.add(new Paragraph("\nEXPENSE TRANSACTIONS").setBold());
        Table expTable = new Table(5);
        expTable.addCell("Date"); expTable.addCell("Category");
        expTable.addCell("Amount"); expTable.addCell("Payment"); expTable.addCell("Description");
        expenses.forEach(e -> {
            expTable.addCell(e.getTransactionDate().toString());
            expTable.addCell(e.getCategory().toString());
            expTable.addCell("$" + e.getAmount());
            expTable.addCell(e.getPaymentMethod() != null ? e.getPaymentMethod().toString() : "");
            expTable.addCell(e.getDescription() != null ? e.getDescription() : "");
        });
        doc.add(expTable);
        doc.close();
        return baos.toByteArray();
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
