package com.haunc0716.fithire.dto.admin.response;

import java.util.List;

public record DashboardStatsResponse(
    Long totalUsers,
    Long totalPayments,
    Long successfulPayments,
    Long pendingPayments,
    Long totalRevenue,
    Long totalAiTokens,
    Long todayAiTokens,
    String totalAiCostUsd,
    List<DailyUserStats> dailyUserStats,
    List<DailyPaymentStats> dailyPaymentStats
) {
    public record DailyUserStats(
        String date,
        Long count
    ) {}

    public record DailyPaymentStats(
        String date,
        Long count,
        Long revenue
    ) {}
}
