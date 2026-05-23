package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.CvAiProperties;
import com.haunc0716.fithire.configuration.CvGeminiProperties;
import com.haunc0716.fithire.enums.AiRequestStatus;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.service.AiUsageLogService;
import com.haunc0716.fithire.service.CvAiClient;
import com.haunc0716.fithire.util.GeminiResponseParser;
import com.haunc0716.fithire.util.JsonCleanerUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

@Service
@RequiredArgsConstructor
public class GeminiCvClient implements CvAiClient {

    @Qualifier("geminiRestTemplate")
    private final RestTemplate geminiRestTemplate;
    private final ObjectMapper objectMapper;
    private final CvGeminiProperties cvGeminiProperties;
    private final CvAiProperties cvAiProperties;
    private final AiUsageLogService aiUsageLogService;
    private final AtomicLong nextAllowedRequestAtMs = new AtomicLong(0);

    @Override
    public String generateJson(
            String prompt,
            AiUseCase useCase,
            Long userId,
            String referenceId
    ) {

        validateProvider();

        if (prompt == null || prompt.isBlank()) {
            throw new RuntimeException("Prompt is empty");
        }

        if (cvGeminiProperties.getApiKey() == null ||
                cvGeminiProperties.getApiKey().isBlank()) {
            throw new RuntimeException("Gemini API key is missing");
        }

        enforceRateLimit();

        String url =
                cvGeminiProperties.getEndpoint() + "/"
                        + cvGeminiProperties.getModel()
                        + ":generateContent?key="
                        + cvGeminiProperties.getApiKey();

        Map<String, Object> body =
                Map.of(
                        "contents",
                        new Object[]{
                                Map.of(
                                        "parts",
                                        new Object[]{
                                                Map.of(
                                                        "text",
                                                        prompt
                                                )
                                        }
                                )
                        },
                        "generationConfig",
                        Map.of(
                                "temperature",
                                cvGeminiProperties.getTemperature(),
                                "maxOutputTokens",
                                cvGeminiProperties.getMaxTokens(),
                                "responseMimeType",
                                "application/json"
                        )
                );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> entity =
                new HttpEntity<>(
                        body,
                        headers
                );

        int maxAttempts =
                Math.max(1, cvGeminiProperties.getMaxRetries() + 1);

        long startedAt = System.currentTimeMillis();

        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                ResponseEntity<String> response =
                        geminiRestTemplate.exchange(
                                url,
                                HttpMethod.POST,
                                entity,
                                String.class
                        );

                String rawBody = response.getBody();

                if (rawBody == null || rawBody.isBlank()) {
                    throw new RuntimeException("Gemini response is empty");
                }

                String text =
                        GeminiResponseParser
                                .extractText(rawBody);

                String cleanJson =
                        JsonCleanerUtil.clean(text);

                TokenUsage usage =
                        parseGeminiUsage(rawBody);

                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.SUCCESS,
                        provider(),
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

                String errorBody =
                        ex.getResponseBodyAsString();

                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.FAILED,
                        provider(),
                        model(),
                        referenceId,
                        ex.getStatusCode().value(),
                        null,
                        null,
                        null,
                        BigDecimal.ZERO,
                        System.currentTimeMillis() - startedAt,
                        buildGeminiErrorMessage(ex),
                        errorBody
                );

                throw new RuntimeException(
                        buildGeminiErrorMessage(ex),
                        ex
                );
            } catch (RestClientException ex) {
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.FAILED,
                        provider(),
                        model(),
                        referenceId,
                        null,
                        null,
                        null,
                        null,
                        BigDecimal.ZERO,
                        System.currentTimeMillis() - startedAt,
                        "Cannot call Gemini service: " + ex.getMessage(),
                        null
                );

                throw new RuntimeException(
                        "Cannot call Gemini service",
                        ex
                );
            } catch (RuntimeException ex) {
                aiUsageLogService.log(
                        userId,
                        useCase,
                        AiRequestStatus.FAILED,
                        provider(),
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

        throw new RuntimeException("Gemini request failed");
    }

    @Override
    public String provider() {
        return "GEMINI";
    }

    @Override
    public String model() {
        return cvGeminiProperties.getModel();
    }

    private void validateProvider() {
        String provider =
                cvAiProperties.getProvider() == null
                        ? ""
                        : cvAiProperties.getProvider().trim().toLowerCase();

        if (!"gemini".equals(provider)) {
            throw new RuntimeException(
                    "Unsupported CV AI provider: " + cvAiProperties.getProvider()
            );
        }
    }

    private boolean shouldRetry(
            int statusCode
    ) {

        return statusCode == 429 || statusCode >= 500;
    }

    private void sleepBeforeRetry(
            int attempt
    ) {

        long waitMs = Math.min(2000L, 300L * attempt);

        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
        }
    }

    private void enforceRateLimit() {
        int rateLimit = cvGeminiProperties.getRateLimitPerSecond();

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

    private TokenUsage parseGeminiUsage(
            String rawBody
    ) {

        try {
            JsonNode root =
                    objectMapper.readTree(rawBody);
            JsonNode usageNode =
                    root.path("usageMetadata");

            return new TokenUsage(
                    nullableInt(usageNode.path("promptTokenCount")),
                    nullableInt(usageNode.path("candidatesTokenCount")),
                    nullableInt(usageNode.path("totalTokenCount"))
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
                cvGeminiProperties.getInputCostPer1kTokens()
                        .multiply(BigDecimal.valueOf(promptTokens == null ? 0 : promptTokens))
                        .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP);

        BigDecimal completionTokenCost =
                cvGeminiProperties.getOutputCostPer1kTokens()
                        .multiply(BigDecimal.valueOf(completionTokens == null ? 0 : completionTokens))
                        .divide(BigDecimal.valueOf(1000), 8, RoundingMode.HALF_UP);

        return promptTokenCost
                .add(completionTokenCost)
                .setScale(6, RoundingMode.HALF_UP);
    }

    private String buildGeminiErrorMessage(
            HttpStatusCodeException ex
    ) {

        String bodyText =
                ex.getResponseBodyAsString();

        if (bodyText == null || bodyText.isBlank()) {
            return "Gemini request failed: " + ex.getStatusCode();
        }

        try {
            JsonNode root =
                    objectMapper.readTree(bodyText);
            String message =
                    root.path("error")
                            .path("message")
                            .asText("");

            if (!message.isBlank()) {
                return "Gemini request failed: " + message;
            }
        } catch (Exception ignored) {
            // no-op
        }

        return "Gemini request failed: " + bodyText;
    }

    private record TokenUsage(
            Integer promptTokens,
            Integer completionTokens,
            Integer totalTokens
    ) {
    }
}
