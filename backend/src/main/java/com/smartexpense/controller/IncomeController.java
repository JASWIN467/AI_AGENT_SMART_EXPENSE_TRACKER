package com.smartexpense.controller;

import com.smartexpense.dto.Dtos.*;
import com.smartexpense.service.IncomeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/income")
@RequiredArgsConstructor
public class IncomeController {

    private final IncomeService incomeService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<IncomeResponse>>> getAll(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return ResponseEntity.ok(ApiResponse.ok(incomeService.getAll(user.getUsername(), start, end)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<IncomeResponse>> create(
            @AuthenticationPrincipal UserDetails user,
            @Valid @RequestBody IncomeRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(incomeService.create(user.getUsername(), request)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<IncomeResponse>> update(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long id,
            @Valid @RequestBody IncomeRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(incomeService.update(user.getUsername(), id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal UserDetails user,
            @PathVariable Long id) {
        incomeService.delete(user.getUsername(), id);
        return ResponseEntity.ok(ApiResponse.ok("Income deleted", null));
    }
}
