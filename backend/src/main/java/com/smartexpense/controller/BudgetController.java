package com.smartexpense.controller;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.service.BudgetService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/budgets")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<BudgetResponse>>> getAll(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year) {
        if (month != null && year != null) {
            return ResponseEntity.ok(ApiResponse.ok(budgetService.getByMonth(user.getUsername(), month, year)));
        }
        LocalDate now = LocalDate.now();
        return ResponseEntity.ok(ApiResponse.ok(
                budgetService.getByMonth(user.getUsername(), now.getMonthValue(), now.getYear())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<BudgetResponse>> create(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(budgetService.create(user.getUsername(), request)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BudgetResponse>> update(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long id,
            @Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(budgetService.update(user.getUsername(), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long id) {
        budgetService.delete(user.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.ok("Budget deleted", null));
    }
}
