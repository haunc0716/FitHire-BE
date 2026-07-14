package com.haunc0716.fithire.dto.admin.response;

import java.time.LocalDate;

public record StartupPerformanceReportPreviewResponse(
        LocalDate fromDate,
        LocalDate toDate,
        Long totalUsers,
        Long verifiedUsers,
        Long activeUsers,
        Long paidCustomers,
        Long freeUsers,
        Long revenue,
        Long successfulTransactions,
        Long cvAnalyses,
        Long mockInterviews,
        Long surveyResponses,
        Double averageSatisfaction,
        Double recommendationRate,
        Double userAchievement,
        Double revenueAchievement,
        Double paidCustomerAchievement,
        Double cvAnalysisAchievement,
        Double mockInterviewAchievement
) {
}
