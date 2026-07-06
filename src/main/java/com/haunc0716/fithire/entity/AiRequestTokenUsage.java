package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.AiRequestStatus;
import com.haunc0716.fithire.enums.AiUseCase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "ai_request_token_usages")
public class AiRequestTokenUsage extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ai_usage_log_id", nullable = false)
    private AiUsageLog aiUsageLog;

    @Column(name = "user_id")
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "use_case", nullable = false, length = 64)
    private AiUseCase useCase;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AiRequestStatus status;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(length = 120)
    private String model;

    @Column(name = "reference_id", length = 120)
    private String referenceId;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "prompt_tokens")
    private Integer promptTokens;

    @Column(name = "completion_tokens")
    private Integer completionTokens;

    @Column(name = "total_tokens")
    private Integer totalTokens;

    @Column(name = "estimated_cost_usd", precision = 12, scale = 6)
    private BigDecimal estimatedCostUsd;

    @Column(name = "latency_ms")
    private Long latencyMs;
}
