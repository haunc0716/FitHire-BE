package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.admin.response.AiRequestTokenUsageResponse;
import com.haunc0716.fithire.dto.admin.response.FeatureDailyUsageStatsResponse;
import com.haunc0716.fithire.dto.admin.response.FeatureAiUsageStatsResponse;
import com.haunc0716.fithire.dto.admin.response.UserAiUsageSummaryResponse;
import com.haunc0716.fithire.entity.AiRequestTokenUsage;
import com.haunc0716.fithire.repository.AiRequestTokenUsageRepository;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAiRequestTokenUsageService {

    private static final long FREQUENT_REQUEST_THRESHOLD = 20L;
    private static final long OCCASIONAL_REQUEST_THRESHOLD = 5L;

    private final AiRequestTokenUsageRepository aiRequestTokenUsageRepository;

    @Transactional(readOnly = true)
    public List<AiRequestTokenUsageResponse> getAllTokenUsages() {
        return aiRequestTokenUsageRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<UserAiUsageSummaryResponse> getUserUsageSummaries() {
        Instant now = Instant.now();

        return aiRequestTokenUsageRepository.findUserUsageSummaries()
                .stream()
                .map(row -> toUserSummary(row, now))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FeatureAiUsageStatsResponse> getFeatureUsageStats() {
        return aiRequestTokenUsageRepository.findFeatureUsageStats()
                .stream()
                .map(this::toFeatureStats)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<FeatureDailyUsageStatsResponse> getFeatureDailyUsageStats(int requestedDays) {
        int days = Math.max(7, Math.min(requestedDays, 30));
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(days - 1L);

        Map<String, FeatureDailyUsageStatsResponse> statsByDate = new LinkedHashMap<>();
        for (int index = 0; index < days; index++) {
            LocalDate date = startDate.plusDays(index);
            statsByDate.put(
                    date.toString(),
                    new FeatureDailyUsageStatsResponse(date.toString(), 0L, 0L, 0L, 0L)
            );
        }

        aiRequestTokenUsageRepository.findFeatureDailyUsageStats(
                        startDate.atStartOfDay(),
                        endDate.plusDays(1).atStartOfDay()
                )
                .stream()
                .map(this::toFeatureDailyStats)
                .forEach(item -> statsByDate.put(item.date(), item));

        return List.copyOf(statsByDate.values());
    }

    private AiRequestTokenUsageResponse toResponse(
            AiRequestTokenUsage tokenUsage
    ) {
        return new AiRequestTokenUsageResponse(
                tokenUsage.getId(),
                tokenUsage.getAiUsageLog().getId(),
                tokenUsage.getUserId(),
                tokenUsage.getUseCase(),
                tokenUsage.getStatus(),
                tokenUsage.getProvider(),
                tokenUsage.getModel(),
                tokenUsage.getReferenceId(),
                tokenUsage.getHttpStatus(),
                tokenUsage.getPromptTokens(),
                tokenUsage.getCompletionTokens(),
                tokenUsage.getTotalTokens(),
                tokenUsage.getEstimatedCostUsd(),
                tokenUsage.getLatencyMs(),
                tokenUsage.getCreatedAt(),
                tokenUsage.getUpdatedAt()
        );
    }

    private UserAiUsageSummaryResponse toUserSummary(
            Object[] row,
            Instant now
    ) {
        Long userId = toLong(row[0]);
        String fullName = toStringValue(row[1]);
        String email = toStringValue(row[2]);
        Instant registeredAt = toInstant(row[3]);
        Instant lastLoginAt = toInstant(row[4]);
        Long promptTokens = toLong(row[5]);
        Long completionTokens = toLong(row[6]);
        Long totalTokens = toLong(row[7]);
        Long requestCount = toLong(row[8]);
        Long cvScoringRequestCount = toLong(row[9]);
        Long mockInterviewRequestCount = toLong(row[10]);
        Long todayTokens = toLong(row[11]);
        Long todayRequestCount = toLong(row[12]);
        Instant firstUsageAt = toInstant(row[13]);
        Instant lastUsageAt = toInstant(row[14]);
        Long activeUsageDays = toLong(row[15]);
        Long avgLatencyMs = toLong(row[16]);
        BigDecimal estimatedCostUsd = toBigDecimal(row[17]);
        UsageGroup usageGroup = classify(requestCount);

        Long accountAgeDays = daysBetween(registeredAt, now);
        Long usagePeriodDays = firstUsageAt == null || lastUsageAt == null
                ? 0L
                : daysBetween(firstUsageAt, lastUsageAt) + 1L;

        return new UserAiUsageSummaryResponse(
                userId,
                fullName,
                email,
                promptTokens,
                completionTokens,
                totalTokens,
                requestCount,
                cvScoringRequestCount,
                mockInterviewRequestCount,
                todayTokens,
                todayRequestCount,
                activeUsageDays,
                accountAgeDays,
                usagePeriodDays,
                avgLatencyMs,
                estimatedCostUsd,
                registeredAt,
                lastLoginAt,
                firstUsageAt,
                lastUsageAt,
                usageGroup.code,
                usageGroup.label,
                usageGroup.benefitPolicy,
                usageGroup.discountPercent,
                usageGroup.bonusTokens
        );
    }

    private FeatureAiUsageStatsResponse toFeatureStats(Object[] row) {
        return new FeatureAiUsageStatsResponse(
                toStringValue(row[0]),
                toStringValue(row[1]),
                toLong(row[2]),
                toLong(row[3]),
                toLong(row[4]),
                toLong(row[5])
        );
    }

    private FeatureDailyUsageStatsResponse toFeatureDailyStats(Object[] row) {
        Long cvScoringUsageCount = toLong(row[1]);
        Long mockInterviewUsageCount = toLong(row[2]);
        return new FeatureDailyUsageStatsResponse(
                toStringValue(row[0]),
                cvScoringUsageCount,
                mockInterviewUsageCount,
                cvScoringUsageCount + mockInterviewUsageCount,
                toLong(row[3])
        );
    }

    private UsageGroup classify(
            Long requestCount
    ) {
        long requests = requestCount == null ? 0L : requestCount;

        if (requests >= FREQUENT_REQUEST_THRESHOLD) {
            return new UsageGroup(
                    "FREQUENT",
                    "Dung thuong xuyen",
                    "Uu dai 10% va cong 5,000 token moi thang",
                    10,
                    5_000L
            );
        }

        if (requests >= OCCASIONAL_REQUEST_THRESHOLD) {
            return new UsageGroup(
                    "OCCASIONAL",
                    "Dung thinh thoang",
                    "Goi y goi nang cap va tang 1,000 token dung thu",
                    0,
                    1_000L
            );
        }

        if (requests > 0) {
            return new UsageGroup(
                    "RARE",
                    "It dung",
                    "Gui nhac nho trai nghiem lai tinh nang AI",
                    0,
                    0L
            );
        }

        return new UsageGroup(
                "INACTIVE",
                "Chua su dung AI",
                "Gui huong dan bat dau su dung tinh nang AI",
                0,
                0L
        );
    }

    private Long daysBetween(
            Instant start,
            Instant end
    ) {
        if (start == null || end == null) {
            return 0L;
        }
        long days = ChronoUnit.DAYS.between(start.truncatedTo(ChronoUnit.DAYS), end.truncatedTo(ChronoUnit.DAYS));
        return Math.max(days, 0L);
    }

    private Long toLong(
            Object value
    ) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private BigDecimal toBigDecimal(
            Object value
    ) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal bigDecimal) {
            return bigDecimal;
        }
        if (value instanceof BigInteger bigInteger) {
            return new BigDecimal(bigInteger);
        }
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue());
        }
        return new BigDecimal(value.toString());
    }

    private Instant toInstant(
            Object value
    ) {
        if (value == null) {
            return null;
        }
        if (value instanceof Instant instant) {
            return instant;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toInstant();
        }
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime.toInstant(ZoneOffset.UTC);
        }
        return Instant.parse(value.toString());
    }

    private String toStringValue(
            Object value
    ) {
        return value == null ? null : value.toString();
    }

    private record UsageGroup(
            String code,
            String label,
            String benefitPolicy,
            Integer discountPercent,
            Long bonusTokens
    ) {
    }
}
