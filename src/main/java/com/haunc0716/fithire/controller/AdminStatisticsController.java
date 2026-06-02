package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.admin.response.DashboardStatsResponse;
import com.haunc0716.fithire.service.AdminStatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/statistics")
@RequiredArgsConstructor
@Tag(name = "API Thống kê Admin", description = "Các API thống kê cho quản trị viên.")
public class AdminStatisticsController {

    private final AdminStatisticsService adminStatisticsService;

    @GetMapping("/dashboard")
    @Operation(
            summary = "Lấy thống kê dashboard",
            description = "Trả về số liệu thống kê tổng quan: tổng người dùng, tổng giao dịch, doanh thu."
    )
    public ResponseEntity<DashboardStatsResponse> getDashboardStats(
            @Parameter(description = "Ngày bắt đầu (format: yyyy-MM-dd)")
            @RequestParam(required = false) 
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) 
            LocalDate fromDate,
            
            @Parameter(description = "Ngày kết thúc (format: yyyy-MM-dd)")
            @RequestParam(required = false) 
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) 
            LocalDate toDate
    ) {
        DashboardStatsResponse response = adminStatisticsService.getDashboardStats(fromDate, toDate);
        return ResponseEntity.ok(response);
    }
}