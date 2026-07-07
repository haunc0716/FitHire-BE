package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.AiUsageLog;
import com.haunc0716.fithire.entity.AiRequestTokenUsage;
import com.haunc0716.fithire.enums.AiRequestStatus;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.repository.AiRequestTokenUsageRepository;
import com.haunc0716.fithire.repository.AiUsageLogRepository;
import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class AiUsageLogService {

    private static final int MAX_TEXT_LENGTH = 2000;
    private final AiUsageLogRepository aiUsageLogRepository;
    private final AiRequestTokenUsageRepository aiRequestTokenUsageRepository;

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

        try {
            AiUsageLog usageLog = new AiUsageLog();
            usageLog.setUserId(userId);
            usageLog.setUseCase(useCase);
            usageLog.setStatus(status);
            usageLog.setProvider(provider);
            usageLog.setModel(model);
            usageLog.setReferenceId(referenceId);
            usageLog.setHttpStatus(httpStatus);
            usageLog.setPromptTokens(promptTokens);
            usageLog.setCompletionTokens(completionTokens);
            usageLog.setTotalTokens(totalTokens);
            usageLog.setEstimatedCostUsd(estimatedCostUsd);
            usageLog.setLatencyMs(latencyMs);
            usageLog.setErrorMessage(shorten(errorMessage));
            usageLog.setResponseSnippet(shorten(responseSnippet));

            AiUsageLog savedLog =
                    aiUsageLogRepository.saveAndFlush(usageLog);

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
            aiRequestTokenUsageRepository.saveAndFlush(tokenUsage);
        } catch (RuntimeException ex) {
            log.warn(
                    "Cannot persist AI usage log. useCase={}, status={}, referenceId={}, reason={}",
                    useCase,
                    status,
                    referenceId,
                    ex.getMessage()
            );
        }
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
