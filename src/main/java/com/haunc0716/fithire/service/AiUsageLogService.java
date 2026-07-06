package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.AiUsageLog;
import com.haunc0716.fithire.entity.AiRequestTokenUsage;
import com.haunc0716.fithire.enums.AiRequestStatus;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.repository.AiRequestTokenUsageRepository;
import com.haunc0716.fithire.repository.AiUsageLogRepository;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AiUsageLogService {

    private static final int MAX_TEXT_LENGTH = 2000;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final AiRequestTokenUsageRepository aiRequestTokenUsageRepository;

    @Transactional
    public void log(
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
            String errorMessage,
            String responseSnippet
    ) {

        AiUsageLog log = new AiUsageLog();
        log.setUserId(userId);
        log.setUseCase(useCase);
        log.setStatus(status);
        log.setProvider(provider);
        log.setModel(model);
        log.setReferenceId(referenceId);
        log.setHttpStatus(httpStatus);
        log.setPromptTokens(promptTokens);
        log.setCompletionTokens(completionTokens);
        log.setTotalTokens(totalTokens);
        log.setEstimatedCostUsd(estimatedCostUsd);
        log.setLatencyMs(latencyMs);
        log.setErrorMessage(shorten(errorMessage));
        log.setResponseSnippet(shorten(responseSnippet));

        AiUsageLog savedLog =
                aiUsageLogRepository.save(log);

        AiRequestTokenUsage tokenUsage =
                new AiRequestTokenUsage();
        tokenUsage.setAiUsageLog(savedLog);
        tokenUsage.setUserId(userId);
        tokenUsage.setUseCase(useCase);
        tokenUsage.setStatus(status);
        tokenUsage.setProvider(provider);
        tokenUsage.setModel(model);
        tokenUsage.setReferenceId(referenceId);
        tokenUsage.setHttpStatus(httpStatus);
        tokenUsage.setPromptTokens(promptTokens);
        tokenUsage.setCompletionTokens(completionTokens);
        tokenUsage.setTotalTokens(totalTokens);
        tokenUsage.setEstimatedCostUsd(estimatedCostUsd);
        tokenUsage.setLatencyMs(latencyMs);
        aiRequestTokenUsageRepository.save(tokenUsage);
    }

    private String shorten(
            String value
    ) {

        if (value == null || value.isBlank()) {
            return null;
        }

        if (value.length() <= MAX_TEXT_LENGTH) {
            return value;
        }

        return value.substring(0, MAX_TEXT_LENGTH);
    }
}
