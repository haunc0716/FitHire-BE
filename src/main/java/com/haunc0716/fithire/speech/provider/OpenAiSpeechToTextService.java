package com.haunc0716.fithire.speech.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.SpeechToTextProperties;
import com.haunc0716.fithire.speech.dto.TranscriptionResult;
import com.haunc0716.fithire.speech.exception.SpeechErrorCode;
import com.haunc0716.fithire.speech.exception.SpeechException;
import com.haunc0716.fithire.speech.service.SpeechToTextService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

@Service
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "ai.stt", name = "provider", havingValue = "openai", matchIfMissing = true)
public class OpenAiSpeechToTextService implements SpeechToTextService {

    @Qualifier("sttRestTemplate")
    private final RestTemplate sttRestTemplate;
    private final SpeechToTextProperties speechToTextProperties;
    private final ObjectMapper objectMapper;
    private final AtomicLong nextAllowedRequestAtMs = new AtomicLong(0);

    @Override
    public TranscriptionResult transcribe(MultipartFile audioFile) {
        ensureReady();

        byte[] fileBytes;
        try {
            fileBytes = audioFile.getBytes();
        } catch (Exception ex) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_REQUEST_INVALID,
                    "Khong the doc file audio tai len."
            );
        }

        ByteArrayResource resource = new ByteArrayResource(fileBytes) {
            @Override
            public String getFilename() {
                String original = audioFile.getOriginalFilename();
                return (original == null || original.isBlank()) ? "audio.webm" : original;
            }
        };

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("model", speechToTextProperties.getModel());
        body.add("response_format", speechToTextProperties.getResponseFormat());

        String language = speechToTextProperties.getLanguage();
        if (language != null && !language.isBlank()) {
            body.add("language", language);
        }

        HttpHeaders fileHeaders = new HttpHeaders();
        String rawContentType = audioFile.getContentType();
        String normalizedContentType = normalizeContentType(rawContentType);
        if (normalizedContentType == null) {
            fileHeaders.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        } else {
            fileHeaders.setContentType(MediaType.parseMediaType(normalizedContentType));
        }
        body.add("file", new HttpEntity<>(resource, fileHeaders));

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(speechToTextProperties.getApiKey().trim());
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> entity = new HttpEntity<>(body, headers);

        log.info(
                "[STT_PROVIDER_REQUEST] provider={} endpoint={} model={} responseFormat={} language={} filename={} sizeBytes={} contentTypeRaw={} contentTypeNormalized={}",
                speechToTextProperties.normalizedProvider(),
                speechToTextProperties.getEndpoint(),
                speechToTextProperties.getModel(),
                speechToTextProperties.getResponseFormat(),
                speechToTextProperties.getLanguage(),
                resource.getFilename(),
                fileBytes.length,
                rawContentType,
                normalizedContentType
        );

        int maxAttempts = Math.max(1, speechToTextProperties.getMaxRetries() + 1);
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            enforceRateLimit();

            try {
                ResponseEntity<String> response = sttRestTemplate.exchange(
                        speechToTextProperties.getEndpoint(),
                        HttpMethod.POST,
                        entity,
                        String.class
                );

                String rawBody = response.getBody();
                if (rawBody == null || rawBody.isBlank()) {
                    throw new SpeechException(
                            HttpStatus.BAD_GATEWAY,
                            SpeechErrorCode.STT_PROVIDER_ERROR,
                            "Nha cung cap STT tra ve phan hoi rong."
                    );
                }

                JsonNode root = objectMapper.readTree(rawBody);
                String transcript = root.path("text").asText("").trim();

                if (transcript.isBlank()) {
                    throw new SpeechException(
                            HttpStatus.BAD_GATEWAY,
                            SpeechErrorCode.STT_EMPTY_TRANSCRIPT,
                            "Khong the xu ly giong noi hien tai."
                    );
                }

                String resolvedLanguage = root.path("language").asText("").trim();
                if (resolvedLanguage.isBlank()) {
                    resolvedLanguage = speechToTextProperties.getLanguage();
                }

                return TranscriptionResult.builder()
                        .transcript(transcript)
                        .durationMs(0)
                        .language(resolvedLanguage)
                        .confidence(readConfidence(root))
                        .build();
            } catch (HttpStatusCodeException ex) {
                log.warn(
                        "[STT_PROVIDER_HTTP_ERROR] attempt={} status={} endpoint={} body={}",
                        attempt,
                        ex.getStatusCode().value(),
                        speechToTextProperties.getEndpoint(),
                        preview(ex.getResponseBodyAsString(StandardCharsets.UTF_8))
                );
                if (attempt < maxAttempts && shouldRetry(ex.getStatusCode().value())) {
                    sleepBeforeRetry(attempt);
                    continue;
                }
                throw mapHttpException(ex);
            } catch (RestClientException ex) {
                log.warn(
                        "[STT_PROVIDER_CLIENT_ERROR] attempt={} endpoint={} message={}",
                        attempt,
                        speechToTextProperties.getEndpoint(),
                        ex.getMessage(),
                        ex
                );
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                    continue;
                }
                throw mapClientException(ex);
            } catch (SpeechException ex) {
                throw ex;
            } catch (Exception ex) {
                log.error("[STT_PROVIDER_UNEXPECTED_ERROR] endpoint={}", speechToTextProperties.getEndpoint(), ex);
                throw new SpeechException(
                        HttpStatus.BAD_GATEWAY,
                        SpeechErrorCode.STT_PROVIDER_ERROR,
                        "Khong the phan tich phan hoi tu STT provider."
                );
            }
        }

        throw new SpeechException(
                HttpStatus.BAD_GATEWAY,
                SpeechErrorCode.STT_PROVIDER_ERROR,
                "Khong the xu ly giong noi hien tai."
        );
    }

    private void ensureReady() {
        if (!speechToTextProperties.isEnabled()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_CONFIG_INVALID,
                    "Tinh nang STT dang bi tat."
            );
        }

        if (!"openai".equalsIgnoreCase(speechToTextProperties.normalizedProvider())) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_CONFIG_INVALID,
                    "Provider STT hien tai chua duoc ho tro."
            );
        }

        if (speechToTextProperties.getApiKey() == null || speechToTextProperties.getApiKey().isBlank()) {
            throw new SpeechException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    SpeechErrorCode.STT_CONFIG_INVALID,
                    "Chua cau hinh API key cho STT."
            );
        }
    }

    private SpeechException mapHttpException(HttpStatusCodeException ex) {
        int statusCode = ex.getStatusCode().value();
        String providerMessage = extractProviderErrorMessage(ex.getResponseBodyAsString(StandardCharsets.UTF_8));

        if (statusCode == 408 || isTimeoutMessage(providerMessage)) {
            return new SpeechException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    SpeechErrorCode.STT_TIMEOUT,
                    "Khong the xu ly giong noi hien tai."
            );
        }

        if (statusCode == 413) {
            return new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_LARGE,
                    "File audio vuot qua dung luong provider cho phep."
            );
        }

        if (statusCode == 400 && isUnsupportedFormatMessage(providerMessage)) {
            return new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_UNSUPPORTED_FORMAT,
                    "Dinh dang audio khong duoc ho tro."
            );
        }

        return new SpeechException(
                HttpStatus.BAD_GATEWAY,
                SpeechErrorCode.STT_PROVIDER_ERROR,
                "Khong the xu ly giong noi hien tai."
        );
    }

    private SpeechException mapClientException(RestClientException ex) {
        if (isTimeoutException(ex)) {
            return new SpeechException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    SpeechErrorCode.STT_TIMEOUT,
                    "Khong the xu ly giong noi hien tai."
            );
        }

        return new SpeechException(
                HttpStatus.BAD_GATEWAY,
                SpeechErrorCode.STT_PROVIDER_ERROR,
                "Khong the xu ly giong noi hien tai."
        );
    }

    private Double readConfidence(JsonNode root) {
        JsonNode confidenceNode = root.path("confidence");
        if (confidenceNode.isNumber()) {
            return confidenceNode.asDouble();
        }

        JsonNode avgLogProbNode = root.path("avg_logprob");
        if (avgLogProbNode.isNumber()) {
            double logProb = avgLogProbNode.asDouble();
            return Math.max(0.0, Math.min(1.0, Math.exp(logProb)));
        }

        JsonNode segments = root.path("segments");
        if (segments.isArray() && !segments.isEmpty()) {
            JsonNode firstSegment = segments.get(0);
            JsonNode segmentAvgLogProb = firstSegment.path("avg_logprob");
            if (segmentAvgLogProb.isNumber()) {
                double logProb = segmentAvgLogProb.asDouble();
                return Math.max(0.0, Math.min(1.0, Math.exp(logProb)));
            }
        }

        return null;
    }

    private String extractProviderErrorMessage(String bodyText) {
        if (bodyText == null || bodyText.isBlank()) {
            return "";
        }

        try {
            JsonNode root = objectMapper.readTree(bodyText);
            String message = root.path("error").path("message").asText("").trim();
            if (!message.isBlank()) {
                return message;
            }
            return root.path("message").asText("").trim();
        } catch (Exception ignored) {
            return bodyText;
        }
    }

    private boolean shouldRetry(int statusCode) {
        return statusCode == 429 || statusCode >= 500;
    }

    private void sleepBeforeRetry(int attempt) {
        long waitMs = Math.min(3000L, 400L * attempt);
        try {
            Thread.sleep(waitMs);
        } catch (InterruptedException interruptedException) {
            Thread.currentThread().interrupt();
        }
    }

    private void enforceRateLimit() {
        int rateLimit = speechToTextProperties.getRateLimitPerSecond();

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

    private boolean isUnsupportedFormatMessage(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }

        String normalized = message.toLowerCase(Locale.ROOT);
        return normalized.contains("unsupported")
                || normalized.contains("invalid file format")
                || normalized.contains("audio format");
    }

    private boolean isTimeoutMessage(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String normalized = message.toLowerCase(Locale.ROOT);
        return normalized.contains("timeout") || normalized.contains("timed out");
    }

    private boolean isTimeoutException(RestClientException ex) {
        if (ex instanceof ResourceAccessException
                && ex.getMessage() != null
                && ex.getMessage().toLowerCase(Locale.ROOT).contains("timed out")) {
            return true;
        }

        Throwable cause = ex.getCause();
        while (cause != null) {
            String causeMessage = cause.getMessage();
            if (causeMessage != null && causeMessage.toLowerCase(Locale.ROOT).contains("timed out")) {
                return true;
            }
            cause = cause.getCause();
        }

        return false;
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return null;
        }

        String baseType = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        return baseType.isBlank() ? null : baseType;
    }

    private String preview(String text) {
        if (text == null) {
            return "";
        }

        String normalized = text.replaceAll("\\s+", " ").trim();
        int maxLength = 500;
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength) + "...";
    }
}
