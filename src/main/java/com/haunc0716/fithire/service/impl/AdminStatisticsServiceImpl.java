package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.admin.response.DashboardStatsResponse;
import com.haunc0716.fithire.entity.Payment;
import com.haunc0716.fithire.enums.PaymentStatus;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.repository.AiRequestTokenUsageRepository;
import com.haunc0716.fithire.repository.AiUsageLogRepository;
import com.haunc0716.fithire.repository.PaymentRepository;
import com.haunc0716.fithire.repository.UserRepository;
import com.haunc0716.fithire.service.AdminStatisticsService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminStatisticsServiceImpl implements AdminStatisticsService {

    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final AiRequestTokenUsageRepository aiRequestTokenUsageRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardStatsResponse getDashboardStats(LocalDate fromDate, LocalDate toDate) {
        Instant fromInstant = fromDate != null ? fromDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null;
        Instant toInstant = toDate != null ? toDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null;

        Long totalUsers = userRepository.countByRole(Role.USER);
        Long totalPayments = paymentRepository.count();
        Long successfulPayments = paymentRepository.countByStatus(PaymentStatus.SUCCESS);
        Long pendingPayments = paymentRepository.countByStatus(PaymentStatus.PENDING);
        Long totalAiTokens = aiUsageLogRepository.sumTotalTokens();
        LocalDate today = LocalDate.now();
        Long todayAiTokens = aiRequestTokenUsageRepository.sumTotalTokensBetween(
                today.atStartOfDay(),
                today.plusDays(1).atStartOfDay()
        );
        BigDecimal totalAiCostUsd = aiUsageLogRepository.sumEstimatedCostUsd();

        List<Payment> successfulPaymentsList = paymentRepository.findAllByStatus(PaymentStatus.SUCCESS);
        Long totalRevenue = successfulPaymentsList.stream()
                .mapToLong(p -> p.getAmount() != null ? p.getAmount() : 0L)
                .sum();

        List<DashboardStatsResponse.DailyUserStats> dailyUserStats = getDailyUserStats(fromInstant, toInstant);
        List<DashboardStatsResponse.DailyPaymentStats> dailyPaymentStats = getDailyPaymentStats(fromInstant, toInstant);

        return new DashboardStatsResponse(
                totalUsers,
                totalPayments,
                successfulPayments,
                pendingPayments,
                totalRevenue,
                totalAiTokens != null ? totalAiTokens : 0L,
                todayAiTokens != null ? todayAiTokens : 0L,
                totalAiCostUsd != null ? totalAiCostUsd.stripTrailingZeros().toPlainString() : "0",
                dailyUserStats,
                dailyPaymentStats
        );
    }

    private List<DashboardStatsResponse.DailyUserStats> getDailyUserStats(Instant from, Instant to) {
        List<Object[]> rawStats;
        if (from != null && to != null) {
            rawStats = userRepository.countUsersByDateRange(from, to);
        } else {
            rawStats = userRepository.countUsersByCreatedAt();
        }

        return rawStats.stream()
                .map(row -> new DashboardStatsResponse.DailyUserStats(
                        row[0] != null ? row[0].toString() : "unknown",
                        row[1] != null ? ((Number) row[1]).longValue() : 0L
                ))
                .toList();
    }

    private List<DashboardStatsResponse.DailyPaymentStats> getDailyPaymentStats(Instant from, Instant to) {
        List<Object[]> rawStats;
        if (from != null && to != null) {
            rawStats = paymentRepository.sumPaymentsByDateRange(from, to);
        } else {
            rawStats = paymentRepository.sumPaymentsByCreatedAt();
        }

        return rawStats.stream()
                .map(row -> new DashboardStatsResponse.DailyPaymentStats(
                        row[0] != null ? row[0].toString() : "unknown",
                        row[1] != null ? ((Number) row[1]).longValue() : 0L,
                        row[2] != null ? ((Number) row[2]).longValue() : 0L
                ))
                .toList();
    }
}
