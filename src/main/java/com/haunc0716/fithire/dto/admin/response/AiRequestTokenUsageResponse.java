package com.haunc0716.fithire.dto.admin.response;

import com.haunc0716.fithire.enums.AiRequestStatus;
import com.haunc0716.fithire.enums.AiUseCase;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record AiRequestTokenUsageResponse(
        UUID id,
        UUID aiUsageLogId,
        Long userId,
        AiUseCase useCase,
        AiRequestStatus status,
        String provider,
        String model,
        String referenceId,
        Integer httpStatus,
        Integer promptTokens,
        Integer completionTokens,
        Integer totalTokens,
        BigDecimal estimatedCostUsd,
        Long latencyMs,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
