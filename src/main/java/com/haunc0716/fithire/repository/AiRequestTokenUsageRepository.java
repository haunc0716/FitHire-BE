package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AiRequestTokenUsage;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AiRequestTokenUsageRepository extends JpaRepository<AiRequestTokenUsage, UUID> {

    List<AiRequestTokenUsage> findAllByOrderByCreatedAtDesc();

    @Query("select coalesce(sum(a.totalTokens), 0) from AiRequestTokenUsage a")
    Long sumTotalTokens();

    @Query("select coalesce(sum(a.estimatedCostUsd), 0) from AiRequestTokenUsage a")
    BigDecimal sumEstimatedCostUsd();

    @Query("""
            select coalesce(sum(a.totalTokens), 0)
            from AiRequestTokenUsage a
            where a.createdAt >= :startAt and a.createdAt < :endAt
            """)
    Long sumTotalTokensBetween(
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt
    );

    @Query(value = """
            SELECT
                u.id AS user_id,
                u.full_name,
                u.email,
                u.created_at AS registered_at,
                u.last_login_at,
                COALESCE(SUM(t.prompt_tokens), 0) AS prompt_tokens,
                COALESCE(SUM(t.completion_tokens), 0) AS completion_tokens,
                COALESCE(SUM(CASE WHEN t.use_case = 'CV_SCORING' OR t.use_case LIKE 'MOCK_INTERVIEW_%' THEN t.total_tokens ELSE 0 END), 0) AS total_tokens,
                COUNT(DISTINCT CASE
                    WHEN t.use_case = 'CV_SCORING' THEN CONCAT('CV_SCORING:', COALESCE(t.reference_id, CAST(t.id AS TEXT)))
                    WHEN t.use_case LIKE 'MOCK_INTERVIEW_%' THEN CONCAT('MOCK_INTERVIEW:', COALESCE(t.reference_id, CAST(t.id AS TEXT)))
                END) AS request_count,
                COUNT(DISTINCT CASE WHEN t.use_case = 'CV_SCORING' THEN COALESCE(t.reference_id, CAST(t.id AS TEXT)) END) AS cv_scoring_request_count,
                COUNT(DISTINCT CASE WHEN t.use_case LIKE 'MOCK_INTERVIEW_%' THEN COALESCE(t.reference_id, CAST(t.id AS TEXT)) END) AS mock_interview_request_count,
                COALESCE(SUM(CASE WHEN (t.use_case = 'CV_SCORING' OR t.use_case LIKE 'MOCK_INTERVIEW_%') AND t.created_at >= CURRENT_DATE AND t.created_at < CURRENT_DATE + INTERVAL '1 day' THEN t.total_tokens ELSE 0 END), 0) AS today_tokens,
                COUNT(DISTINCT CASE
                    WHEN t.use_case = 'CV_SCORING' AND t.created_at >= CURRENT_DATE AND t.created_at < CURRENT_DATE + INTERVAL '1 day' THEN CONCAT('CV_SCORING:', COALESCE(t.reference_id, CAST(t.id AS TEXT)))
                    WHEN t.use_case LIKE 'MOCK_INTERVIEW_%' AND t.created_at >= CURRENT_DATE AND t.created_at < CURRENT_DATE + INTERVAL '1 day' THEN CONCAT('MOCK_INTERVIEW:', COALESCE(t.reference_id, CAST(t.id AS TEXT)))
                END) AS today_request_count,
                MIN(t.created_at) AS first_usage_at,
                MAX(t.created_at) AS last_usage_at,
                COUNT(DISTINCT CAST(t.created_at AS DATE)) AS active_usage_days,
                COALESCE(AVG(t.latency_ms), 0) AS avg_latency_ms,
                COALESCE(SUM(t.estimated_cost_usd), 0) AS estimated_cost_usd
            FROM users u
            LEFT JOIN ai_request_token_usages t ON t.user_id = u.id
            WHERE u.role = 'USER'
            GROUP BY u.id, u.full_name, u.email, u.created_at, u.last_login_at
            ORDER BY total_tokens DESC, request_count DESC, u.created_at DESC
            """, nativeQuery = true)
    List<Object[]> findUserUsageSummaries();

    @Query(value = """
            SELECT
                CASE
                    WHEN t.use_case = 'CV_SCORING' THEN 'CV_SCORING'
                    WHEN t.use_case LIKE 'MOCK_INTERVIEW_%' THEN 'MOCK_INTERVIEW'
                END AS use_case_group,
                CASE
                    WHEN t.use_case = 'CV_SCORING' THEN 'CV scoring'
                    WHEN t.use_case LIKE 'MOCK_INTERVIEW_%' THEN 'Mock Interview'
                END AS feature_name,
                COUNT(DISTINCT COALESCE(t.reference_id, CAST(t.id AS TEXT))) AS request_count,
                COUNT(DISTINCT CASE WHEN t.created_at >= CURRENT_DATE AND t.created_at < CURRENT_DATE + INTERVAL '1 day' THEN COALESCE(t.reference_id, CAST(t.id AS TEXT)) END) AS today_request_count,
                COALESCE(SUM(t.total_tokens), 0) AS total_tokens,
                COALESCE(SUM(CASE WHEN t.created_at >= CURRENT_DATE AND t.created_at < CURRENT_DATE + INTERVAL '1 day' THEN t.total_tokens ELSE 0 END), 0) AS today_tokens
            FROM ai_request_token_usages t
            WHERE t.use_case = 'CV_SCORING' OR t.use_case LIKE 'MOCK_INTERVIEW_%'
            GROUP BY 1, 2
            ORDER BY request_count DESC, total_tokens DESC
            """, nativeQuery = true)
    List<Object[]> findFeatureUsageStats();

    @Query(value = """
            SELECT
                CAST(t.created_at AS DATE) AS usage_date,
                COUNT(DISTINCT CASE WHEN t.use_case = 'CV_SCORING' THEN COALESCE(t.reference_id, CAST(t.id AS TEXT)) END) AS cv_scoring_usage_count,
                COUNT(DISTINCT CASE WHEN t.use_case LIKE 'MOCK_INTERVIEW_%' THEN COALESCE(t.reference_id, CAST(t.id AS TEXT)) END) AS mock_interview_usage_count,
                COALESCE(SUM(t.total_tokens), 0) AS total_tokens
            FROM ai_request_token_usages t
            WHERE (t.use_case = 'CV_SCORING' OR t.use_case LIKE 'MOCK_INTERVIEW_%')
                AND t.created_at >= :startAt
                AND t.created_at < :endAt
            GROUP BY CAST(t.created_at AS DATE)
            ORDER BY usage_date ASC
            """, nativeQuery = true)
    List<Object[]> findFeatureDailyUsageStats(
            @Param("startAt") LocalDateTime startAt,
            @Param("endAt") LocalDateTime endAt
    );
}
