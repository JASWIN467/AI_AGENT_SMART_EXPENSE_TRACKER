package com.smartexpense.controller;

import com.smartexpense.analytics.DashboardService;
import com.smartexpense.dto.Dtos.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<DashboardSummary>> summary(@AuthenticationPrincipal UserDetails user) {
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getSummary(user.getUsername())));
    }

    @GetMapping("/trends")
    public ResponseEntity<ApiResponse<List<MonthlyTrend>>> trends(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(defaultValue = "0") int year) {
        int y = year == 0 ? LocalDate.now().getYear() : year;
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getMonthlyTrends(user.getUsername(), y)));
    }

    @GetMapping("/categories")
    public ResponseEntity<ApiResponse<List<CategoryBreakdown>>> categories(
            @AuthenticationPrincipal UserDetails user,
            @RequestParam(defaultValue = "0") int month,
            @RequestParam(defaultValue = "0") int year) {
        LocalDate now = LocalDate.now();
        int m = month == 0 ? now.getMonthValue() : month;
        int y = year == 0 ? now.getYear() : year;
        return ResponseEntity.ok(ApiResponse.ok(dashboardService.getCategoryBreakdown(user.getUsername(), m, y)));
    }
}
