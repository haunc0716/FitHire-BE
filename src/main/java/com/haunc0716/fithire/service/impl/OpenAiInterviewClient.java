package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.InterviewOpenAiProperties;
import com.haunc0716.fithire.enums.AiRequestStatus;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.AiUsageLogService;
import com.haunc0716.fithire.service.mockinterview.ai.provider.InterviewAiProvider;
import com.haunc0716.fithire.util.JsonCleanerUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Service
@RequiredArgsConstructor
public class OpenAiInterviewClient implements InterviewAiProvider {

    @Qualifier("openAiRestTemplate")
    private final RestTemplate openAiRestTemplate;
    private final ObjectMapper objectMapper;
    private final InterviewOpenAiProperties interviewOpenAiProperties;
    private final AiUsageLogService aiUsageLogService;
    private final AtomicLong nextAllowedRequestAtMs = new AtomicLong(0);

    @Override
    public String generateJson(
            String providerCode,
            String prompt,
            AiUseCase useCase,
            Long userId,
            String referenceId
    ) {

        if (!supports(providerCode)) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unsupported interview AI provider: " + providerCode
            );
        }

        if (prompt == null || prompt.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Prompt không hop le."
            );
        }

        if (interviewOpenAiProperties.getApiKey() == null ||
                interviewOpenAiProperties.getApiKey().isBlank()) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Chưa cau hinh API key cho Interview AI."
            );
        }

        enforceRateLimit();

        Map<String, Object> payload =
                Map.of(
                        "model",
                        interviewOpenAiProperties.getModel(),
                        "messages",
                        List.of(
                                Map.of(
                                        "role",
                                        "system",
                                        "content",
                                        "You are a strict JSON generator. Return valid JSON only."
                                ),
                                Map.of(
                                        "role",
                                        "user",
                                        "content",
                                        prompt
                                )
                        ),
                        "temperature",
                        interviewOpenAiProperties.getTemperature(),
                        "max_tokens",
                        interviewOpenAiProperties.getMaxTokens()
                );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(interviewOpenAiProperties.getApiKey());

        HttpEntity<Map<String, Object>> entity =
                new HttpEntity<>(
                        payload,
                        headers
                );

        int maxAttempts =
                Math.max(1, interviewOpenAiProperties.getMaxRetries() + 1);

        long startedAt = System.currentTimeMillis();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                ResponseEntity<String> response =
                        openAiRestTemplate.exchange(
                                interviewOpenAiProperties.getEndpoint(),
                                HttpMethod.POST,
                                entity,
                                String.class
                        );

                String rawBody = response.getBody();

                if (rawBody == null || rawBody.isBlank()) {
                    throw new ApiException(
                            HttpStatus.BAD_GATEWAY,
                            "NEXAI trả về du lieu rong."
                    );
                }

                String cleanJson =
                        JsonCleanerUtil.clean(
                                extractOpenAiContent(rawBody)
                        );

                TokenUsage usage =
                        parseOpenAiUsage(rawBody);

                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.SUCCESS,
                        providerName(providerCode),
                        model(),
                        referenceId,
                        response.getStatusCode().value(),
                        usage.promptTokens(),
                        usage.completionTokens(),
                        usage.totalTokens(),
                        estimateCost(
                                usage.promptTokens(),
                                usage.completionTokens()
                        ),
                        System.currentTimeMillis() - startedAt,
                        null,
                        rawBody
                );

                return cleanJson;
            } catch (HttpStatusCodeException ex) {
                if (attempt < maxAttempts &&
                        shouldRetry(ex.getStatusCode().value())) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                String errorBody = ex.getResponseBodyAsString();

                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.FAILED,
                        providerName(providerCode),
                        model(),
                        referenceId,
                        ex.getStatusCode().value(),
                        null,
                        null,
                        null,
                        BigDecimal.ZERO,
                        System.currentTimeMillis() - startedAt,
                        buildOpenAiErrorMessage(ex),
                        errorBody
                );

                throw buildAiException(ex);
            } catch (RestClientException ex) {
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.FAILED,
                        providerName(providerCode),
                        model(),
                        referenceId,
                        null,
                        null,
                        null,
                        null,
                        BigDecimal.ZERO,
                        System.currentTimeMillis() - startedAt,
                        "Cannot call AI service: " + ex.getMessage(),
                        null
                );

                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "Không the kết nối den NEXAI."
                );
            } catch (RuntimeException ex) {
                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.FAILED,
                        providerName(providerCode),
                        model(),
                        referenceId,
                        null,
                        null,
                        null,
                        null,
                        BigDecimal.ZERO,
                        System.currentTimeMillis() - startedAt,
                        ex.getMessage(),
                        null
                );
                throw ex;
            }
        }

        throw new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Yêu cầu NEXAI thất bại."
        );
    }

    @Override
    public boolean supports(
            String providerCode
    ) {
        if (providerCode == null ||
                providerCode.isBlank()) {
            return false;
        }

        String normalized =
                providerCode.trim()
                        .toLowerCase(Locale.ROOT);

        return "openai".equals(normalized) ||
                "nexai".equals(normalized);
    }

    @Override
    public String providerName(
            String providerCode
    ) {

        if (providerCode == null ||
                providerCode.isBlank()) {
            return "NEXAI";
        }

        return providerCode.trim()
                .toUpperCase(Locale.ROOT);
    }

    @Override
    public String model() {
        return interviewOpenAiProperties.getModel();
    }

    private boolean shouldRetry(
            int statusCode
    ) {

        return statusCode == 429 || statusCode >= 500;
    }

    private void sleepBeforeRetry(
            int attempt
    ) {

        long waitMs = Math.min(3000L, 400L * attempt);

        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
        }
    }

    private void enforceRateLimit() {
        int rateLimit = interviewOpenAiProperties.getRateLimitPerSecond();

        if (rateLimit <= 0) {
            return;
        }

        long intervalMs = Math.max(1L, 1000L / rateLimit);

        while (true) {
            long now = System.currentTimeMillis();
            long allowedAt = nextAllowedRequestAtMs.get();

            if (allowedAt > now) {
                try {
                    Thread.sleep(allowedAt - now);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                }
                continue;
            }

            long nextAllowedAt = now + intervalMs;
            if (nextAllowedRequestAtMs.compareAndSet(allowedAt, nextAllowedAt)) {
                return;
            }
        }
    }

    private String extractOpenAiContent(
            String rawBody
    ) {

        try {
            JsonNode root =
                    objectMapper.readTree(rawBody);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                String errorMessage =
                        root.path("error")
                                .path("message")
                                .asText("");
                if (!errorMessage.isBlank()) {
                    throw new ApiException(
                            HttpStatus.BAD_GATEWAY,
                            "NEXAI loi: " + errorMessage
                    );
                }
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "NEXAI không trả về câu trả lời hop le."
                );
            }

            String content =
                    choices.get(0)
                            .path("message")
                            .path("content")
                            .asText("")
                            .trim();

            if (content.isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "NEXAI trả về nội dung rong."
                );
            }

            return content;
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Không the doc phan hoi tu NEXAI."
            );
        }
    }

    private TokenUsage parseOpenAiUsage(
            String rawBody
    ) {

        try {
            JsonNode root =
                    objectMapper.readTree(rawBody);
            JsonNode usageNode =
                    root.path("usage");

            return new TokenUsage(
                    nullableInt(usageNode.path("prompt_tokens")),
                    nullableInt(usageNode.path("completion_tokens")),
                    nullableInt(usageNode.path("total_tokens"))
            );
        } catch (Exception ex) {
            return new TokenUsage(null, null, null);
        }
    }

    private Integer nullableInt(
            JsonNode node
    ) {

        if (node == null || node.isMissingNode() || node.isNull()) {
            return null;
        }

        if (!node.canConvertToInt()) {
            return null;
        }

        return node.asInt();
    }

    private BigDecimal estimateCost(
            Integer promptTokens,
            Integer completionTokens
    ) {

        if (promptTokens == null && completionTokens == null) {
            return BigDecimal.ZERO;
        }

        BigDecimal promptTokenCost =
                interviewOpenAiProperties.getInputCostPer1kTokens()
                        .multiply(BigDecimal.valueOf(promptTokens == null ? 0 : promptTokens))
                        .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP);

        BigDecimal completionTokenCost =
                interviewOpenAiProperties.getOutputCostPer1kTokens()
                        .multiply(BigDecimal.valueOf(completionTokens == null ? 0 : completionTokens))
                        .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP);

        return promptTokenCost
                .add(completionTokenCost)
                .setScale(6, RoundingMode.HALF_UP);
    }

    private String buildOpenAiErrorMessage(
            HttpStatusCodeException ex
    ) {

        String bodyText =
                ex.getResponseBodyAsString();

        if (bodyText == null || bodyText.isBlank()) {
            return "NEXAI yêu cầu thất bại: " + ex.getStatusCode();
        }

        try {
            JsonNode root =
                    objectMapper.readTree(bodyText);
            String message =
                    root.path("error")
                            .path("message")
                            .asText("");
            if (!message.isBlank()) {
                return "NEXAI yêu cầu thất bại: " + message;
            }
        } catch (Exception ignored) {
            // no-op
        }

        return "NEXAI yêu cầu thất bại: " + bodyText;
    }

    private ApiException buildAiException(
            HttpStatusCodeException ex
    ) {

        int statusCode =
                ex.getStatusCode().value();

        if (statusCode == 401 || statusCode == 403) {
            return new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Xác thực NEXAI thất bại. Vui lòng kiem tra API key."
            );
        }

        if (statusCode == 429) {
            return new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "NEXAI dang quá tải hoac ban da vuot giới hạn. Vui lòng thu lai sau."
            );
        }

        if (statusCode >= 500) {
            return new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "NEXAI tạm thời loi. Vui lòng thu lai sau."
            );
        }

        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                buildOpenAiErrorMessage(ex)
        );
    }

    private record TokenUsage(
            Integer promptTokens,
            Integer completionTokens,
            Integer totalTokens
    ) {
    }
}
