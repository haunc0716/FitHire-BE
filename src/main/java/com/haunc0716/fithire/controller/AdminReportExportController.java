package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.admin.request.StartupPerformanceReportRequest;
import com.haunc0716.fithire.dto.admin.response.StartupPerformanceReportPreviewResponse;
import com.haunc0716.fithire.service.StartupPerformanceReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "API Admin Báo cáo", description = "Tạo báo cáo hiệu quả vận hành dành cho quản trị viên.")
public class AdminReportExportController {

    private final StartupPerformanceReportService reportService;

    @PostMapping("/startup-performance/preview")
    @Operation(summary = "Xem trước chỉ số báo cáo hiệu quả vận hành")
    public ResponseEntity<StartupPerformanceReportPreviewResponse> preview(
            @Valid @RequestBody StartupPerformanceReportRequest request
    ) {
        return ResponseEntity.ok(reportService.preview(request));
    }

    @PostMapping(value = "/startup-performance/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Tạo báo cáo hiệu quả vận hành dạng PDF")
    public ResponseEntity<byte[]> generatePdf(
            @Valid @RequestBody StartupPerformanceReportRequest request
    ) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("fithire-startup-performance-report.pdf")
                        .build()
                        .toString())
                .body(reportService.generatePdf(request));
    }

    @PostMapping(value = "/startup-performance/excel")
    @Operation(summary = "Tạo báo cáo hiệu quả vận hành dạng Excel")
    public ResponseEntity<byte[]> generateExcel(
            @Valid @RequestBody StartupPerformanceReportRequest request
    ) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("fithire-startup-performance-report.xlsx")
                        .build()
                        .toString())
                .body(reportService.generateExcel(request));
    }
}
