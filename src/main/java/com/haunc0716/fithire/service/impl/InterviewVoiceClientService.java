package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.InterviewVoiceProperties;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.SpeechToTextService;
import com.haunc0716.fithire.service.TextToSpeechService;
import com.haunc0716.fithire.service.mockinterview.model.VoiceTranscriptionResult;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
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
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class InterviewVoiceClientService
        implements SpeechToTextService, TextToSpeechService {

    @Qualifier("voiceRestTemplate")
    private final RestTemplate voiceRestTemplate;
    private final InterviewVoiceProperties interviewVoiceProperties;
    private final ObjectMapper objectMapper;
    private final AtomicLong nextAllowedRequestAtMs = new AtomicLong(0);

    @Override
    public VoiceTranscriptionResult transcribe(
            MultipartFile file
    ) {

        ensureVoiceFeatureReady();

        if (file == null || file.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "File audio là bắt buộc."
            );
        }

        enforceRateLimit();

        ByteArrayResource resource;
        try {
            byte[] bytes = file.getBytes();
            resource = new ByteArrayResource(bytes) {
                @Override
                public String getFilename() {
                    String original = file.getOriginalFilename();
                    return original == null || original.isBlank()
                            ? "audio.webm"
                            : original;
                }
            };
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Không thể đọc file audio đã tải lên."
            );
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("model", interviewVoiceProperties.getTranscribeModel());
        body.add("response_format", interviewVoiceProperties.getTranscribeResponseFormat());

        String language = interviewVoiceProperties.getTranscribeLanguage();
        if (language != null && !language.isBlank()) {
            body.add("language", language);
        }

        HttpHeaders fileHeaders = new HttpHeaders();
        String contentType = file.getContentType();
        if (contentType == null || contentType.isBlank()) {
            fileHeaders.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        } else {
            fileHeaders.setContentType(MediaType.parseMediaType(contentType));
        }
        body.add("file", new HttpEntity<>(resource, fileHeaders));

        HttpHeaders headers = buildAuthorizationHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);

        HttpEntity<MultiValueMap<String, Object>> entity = new HttpEntity<>(body, headers);

        int maxAttempts = Math.max(1, interviewVoiceProperties.getMaxRetries() + 1);
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                ResponseEntity<String> response = voiceRestTemplate.exchange(
                        interviewVoiceProperties.getTranscribeEndpoint(),
                        HttpMethod.POST,
                        entity,
                        String.class
                );

                String rawBody = response.getBody();
                if (rawBody == null || rawBody.isBlank()) {
                    throw new ApiException(
                            HttpStatus.BAD_GATEWAY,
                            "Nhà cung cấp STT trả về phản hồi rỗng."
                    );
                }

                JsonNode root = objectMapper.readTree(rawBody);
                String transcript = root.path("text").asText("").trim();

                if (transcript.isBlank()) {
                    throw new ApiException(
                            HttpStatus.BAD_GATEWAY,
                            "Nhà cung cấp STT trả về transcript rỗng."
                    );
                }

                return new VoiceTranscriptionResult(
                        transcript,
                        readConfidence(root),
                        interviewVoiceProperties.getProvider().trim().toUpperCase(Locale.ROOT),
                        interviewVoiceProperties.getTranscribeModel()
                );
            } catch (HttpStatusCodeException ex) {
                if (attempt < maxAttempts && shouldRetry(ex.getStatusCode().value())) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                throw buildVoiceApiException(
                        ex,
                        "STT"
                );
            } catch (RestClientException ex) {
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "Không thể kết nối đến dịch vụ STT: " + ex.getMessage()
                );
            } catch (RuntimeException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "Không thể phân tích phản hồi STT."
                );
            }
        }

        throw new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Yêu cầu STT thất bại."
        );
    }

    @Override
    public byte[] generateSpeech(
            String text,
            String voice
    ) {

        ensureVoiceFeatureReady();

        if (text == null || text.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Văn bản đầu vào cho TTS là bắt buộc."
            );
        }

        String normalizedText = text.trim();
        if (normalizedText.length() > interviewVoiceProperties.getMaxInputTextLength()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Văn bản quá dài cho TTS."
            );
        }

        enforceRateLimit();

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
            try {
                ResponseEntity<byte[]> response = voiceRestTemplate.exchange(
                        interviewVoiceProperties.getSpeakEndpoint(),
                        HttpMethod.POST,
                        entity,
                        byte[].class
                );

                byte[] audioBytes = response.getBody();
                if (audioBytes == null || audioBytes.length == 0) {
                    throw new ApiException(
                            HttpStatus.BAD_GATEWAY,
                            "Nhà cung cấp TTS trả về audio rỗng."
                    );
                }

                return audioBytes;
            } catch (HttpStatusCodeException ex) {
                if (attempt < maxAttempts && shouldRetry(ex.getStatusCode().value())) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                throw buildVoiceApiException(
                        ex,
                        "TTS"
                );
            } catch (RestClientException ex) {
                if (attempt < maxAttempts) {
                    sleepBeforeRetry(attempt);
                    continue;
                }

                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "Không thể kết nối đến dịch vụ TTS: " + ex.getMessage()
                );
            }
        }

        throw new ApiException(
                HttpStatus.BAD_GATEWAY,
                "Yêu cầu TTS thất bại."
        );
    }

    private void ensureVoiceFeatureReady() {
        if (!interviewVoiceProperties.isEnabled()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Tính năng giọng nói đang bị tắt."
            );
        }

        String apiKey = interviewVoiceProperties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Chưa cấu hình API key cho tính năng giọng nói."
            );
        }
    }

    private HttpHeaders buildAuthorizationHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(interviewVoiceProperties.getApiKey());
        headers.setAccept(List.of(MediaType.APPLICATION_JSON, MediaType.APPLICATION_OCTET_STREAM));
        return headers;
    }

    private String normalizeVoice(
            String voice
    ) {

        if (voice == null || voice.isBlank()) {
            return interviewVoiceProperties.getSpeakVoice();
        }

        return voice.trim();
    }

    private Double readConfidence(
            JsonNode root
    ) {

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

    private ApiException buildVoiceApiException(
            HttpStatusCodeException ex,
            String operation
    ) {

        int statusCode = ex.getStatusCode().value();

        if (statusCode == 401 || statusCode == 403) {
            return new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    operation + " xác thực thất bại. Vui lòng kiểm tra API key."
            );
        }

        if (statusCode == 429) {
            return new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    operation + " đang bị giới hạn tần suất. Vui lòng thử lại sau."
            );
        }

        if (statusCode >= 500) {
            return new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    operation + " tạm thời không khả dụng."
            );
        }

        String bodyText = ex.getResponseBodyAsString(StandardCharsets.UTF_8);
        if (bodyText == null || bodyText.isBlank()) {
            return new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    operation + " yêu cầu thất bại: " + ex.getStatusCode()
            );
        }

        try {
            JsonNode root = objectMapper.readTree(bodyText);
            String message = root.path("error").path("message").asText("").trim();
            if (!message.isBlank()) {
                return new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        operation + " yêu cầu thất bại: " + message
                );
            }
        } catch (Exception ignored) {
            // no-op
        }

        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                operation + " yêu cầu thất bại: " + bodyText
        );
    }
}
