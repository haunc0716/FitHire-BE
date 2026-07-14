package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.admin.request.StartupPerformanceReportRequest;
import com.haunc0716.fithire.dto.admin.response.StartupPerformanceReportPreviewResponse;

public interface StartupPerformanceReportService {

    StartupPerformanceReportPreviewResponse preview(StartupPerformanceReportRequest request);

    byte[] generatePdf(StartupPerformanceReportRequest request);

    byte[] generateExcel(StartupPerformanceReportRequest request);
}
