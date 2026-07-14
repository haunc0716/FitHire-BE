package com.haunc0716.fithire.dto.admin.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record StartupPerformanceReportRequest(
        @NotNull(message = "fromDate is required.")
        LocalDate fromDate,

        @NotNull(message = "toDate is required.")
        LocalDate toDate,

        @Min(0)
        Long targetUsers,

        @Min(0)
        Long targetRevenue,

        @Min(0)
        Long targetPaidCustomers,

        @Min(0)
        Long targetCvAnalyses,

        @Min(0)
        Long targetMockInterviews,

        List<String> sections
) {
}
