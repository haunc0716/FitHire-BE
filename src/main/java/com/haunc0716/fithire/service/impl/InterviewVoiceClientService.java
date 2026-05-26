package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.InterviewVoiceProperties;
import com.haunc0716.fithire.exception.VoiceErrorCode;
import com.haunc0716.fithire.exception.VoiceServiceException;
import com.haunc0716.fithire.service.TextToSpeechService;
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
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Service
@RequiredArgsConstructor
public class InterviewVoiceClientService implements TextToSpeechService {

    @Qualifier("voiceRestTemplate")
    private final RestTemplate voiceRestTemplate;
    private final InterviewVoiceProperties interviewVoiceProperties;
    private final ObjectMapper objectMapper;
    private final AtomicLong nextAllowedRequestAtMs = new AtomicLong(0);

    @Override
    public byte[] generateSpeech(String text, String voice) {
        ensureVoiceFeatureReady();

        if (text == null || text.isBlank()) {
            throw new VoiceServiceException(
                    HttpStatus.BAD_REQUEST,
                    VoiceErrorCode.TTS_REQUEST_INVALID,
                    "Van ban dau vao cho TTS la bat buoc."
            );
        }

        String normalizedText = text.trim();
        if (normalizedText.length() > interviewVoiceProperties.getMaxInputTextLength()) {
            throw new VoiceServiceException(
                    HttpStatus.BAD_REQUEST,
                    VoiceErrorCode.TTS_REQUEST_INVALID,
                    "Van ban qua dai cho TTS."
            );
        }

        Map<String, Object> payload = Map.of(
                "model", interviewVoiceProperties.getSpeakModel(),
                "voice", normalizeVoice(voice),
                "input", normalizedText,
                "response_format", interviewVoiceProperties.getSpeakFormat(),
                "speed", interviewVoiceProperties.getSpeakSpeed()
        );

        HttpHeaders headers = buildAuthorizationHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);

        int maxAttempts = Math.max(1, interviewVoiceProperties.getMaxRetries() + 1);
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            enforceRateLimit();

            try {
                ResponseEntity<byte[]> response = voiceRestTemplate.exchange(
                        interviewVoiceProperties.getSpeakEndpoint(),
                        HttpMethod.POST,
                        entity,
                        byte[].class
                );

                byte[] audioBytes = response.getBody();
                if (audioBytes == null || audioBytes.length == 0) {
                    throw new VoiceServiceException(
                            HttpStatus.BAD_GATEWAY,
                            VoiceErrorCode.TTS_RESPONSE_INVALID,
                            "Nha cung cap TTS tra ve audio rong."
                    );
                }

                return audioBytes;
            } catch (HttpStatusCodeException ex) {
                if (attempt < maxAttempts && shouldRetry(ex.getStatusCode().value())) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                throw buildVoiceApiException(ex);
            } catch (RestClientException ex) {
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                throw buildVoiceClientException(ex);
            }
        }

        throw new VoiceServiceException(
                HttpStatus.SERVICE_UNAVAILABLE,
                VoiceErrorCode.TTS_PROVIDER_UNAVAILABLE,
                "Yeu cau TTS that bai."
        );
    }

    private void ensureVoiceFeatureReady() {
        if (!interviewVoiceProperties.isEnabled()) {
            throw new VoiceServiceException(
                    HttpStatus.BAD_REQUEST,
                    VoiceErrorCode.VOICE_CONFIG_INVALID,
                    "Tinh nang giong noi dang bi tat."
            );
        }

        String apiKey = interviewVoiceProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new VoiceServiceException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    VoiceErrorCode.VOICE_CONFIG_INVALID,
                    "Chua cau hinh API key cho TTS."
            );
        }
    }

    private HttpHeaders buildAuthorizationHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(interviewVoiceProperties.getApiKey());
        headers.setAccept(List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_OCTET_STREAM));
        return headers;
    }

    private String normalizeVoice(String voice) {
        if (voice == null || voice.isBlank()) {
            return interviewVoiceProperties.getSpeakVoice();
        }

        return voice.trim();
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
        int rateLimit = interviewVoiceProperties.getRateLimitPerSecond();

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

    private VoiceServiceException buildVoiceApiException(HttpStatusCodeException ex) {
        int statusCode = ex.getStatusCode().value();
        String bodyText = ex.getResponseBodyAsString(StandardCharsets.UTF_8);
        String providerMessage = extractProviderErrorMessage(bodyText);

        if (statusCode == 401 || statusCode == 403) {
            return new VoiceServiceException(
                    HttpStatus.UNAUTHORIZED,
                    VoiceErrorCode.TTS_AUTH_INVALID,
                    "TTS xac thuc that bai. Vui long kiem tra API key."
            );
        }

        if (statusCode == 429) {
            return new VoiceServiceException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    VoiceErrorCode.TTS_RATE_LIMITED,
                    "TTS dang bi gioi han tan suat. Vui long thu lai sau."
            );
        }

        if (statusCode == 408 || isTimeoutMessage(providerMessage)) {
            return new VoiceServiceException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    VoiceErrorCode.TTS_PROVIDER_TIMEOUT,
                    "TTS qua thoi gian phan hoi tu provider."
            );
        }

        if (statusCode >= 500) {
            return new VoiceServiceException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    VoiceErrorCode.TTS_PROVIDER_UNAVAILABLE,
                    "TTS tam thoi khong kha dung."
            );
        }

        if (providerMessage.isBlank()) {
            return new VoiceServiceException(
                    HttpStatus.BAD_GATEWAY,
                    VoiceErrorCode.TTS_RESPONSE_INVALID,
                    "TTS yeu cau that bai: " + ex.getStatusCode()
            );
        }

        return new VoiceServiceException(
                HttpStatus.BAD_REQUEST,
                VoiceErrorCode.TTS_REQUEST_INVALID,
                "TTS yeu cau that bai: " + providerMessage
        );
    }

    private VoiceServiceException buildVoiceClientException(RestClientException ex) {
        if (isTimeoutException(ex)) {
            return new VoiceServiceException(
                    HttpStatus.GATEWAY_TIMEOUT,
                    VoiceErrorCode.TTS_PROVIDER_TIMEOUT,
                    "Provider TTS qua thoi gian phan hoi."
            );
        }

        return new VoiceServiceException(
                HttpStatus.SERVICE_UNAVAILABLE,
                VoiceErrorCode.TTS_PROVIDER_UNAVAILABLE,
                "Khong the ket noi den dich vu TTS: " + ex.getMessage()
        );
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
}
