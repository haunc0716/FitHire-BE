package com.haunc0716.fithire.service.report;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record StartupPerformanceReportData(
        LocalDate fromDate,
        LocalDate toDate,
        Long targetUsers,
        Long targetRevenue,
        Long targetPaidCustomers,
        Long targetCvAnalyses,
        Long targetMockInterviews,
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
        Map<String, Long> revenueByPlan,
        Map<String, Long> paidCustomersByPlan,
        List<TransactionRow> transactions,
        List<SurveyRow> surveys
) {
    public record TransactionRow(
            Long paymentId,
            String customerName,
            String customerEmail,
            String planCode,
            String planName,
            Long amount,
            String currency,
            String senderAccountNumber,
            Instant paidAt,
            Instant createdAt
    ) {
    }

    public record SurveyRow(
            String customerName,
            String customerEmail,
            Integer overallSatisfaction,
            Integer recommendationLikelihood,
            String likedMost,
            String dissatisfaction,
            String desiredFeatures,
            String userSegment,
            String industry,
            String realInterviewExperience,
            LocalDateTime createdAt
    ) {
    }
}
