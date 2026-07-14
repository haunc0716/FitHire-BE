package com.haunc0716.fithire.speech.service;

import com.haunc0716.fithire.configuration.SpeechToTextProperties;
import com.haunc0716.fithire.speech.dto.TranscriptionResult;
import com.haunc0716.fithire.speech.exception.SpeechErrorCode;
import com.haunc0716.fithire.speech.exception.SpeechException;
import com.haunc0716.fithire.speech.validator.AudioUploadValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpeechTranscriptionOrchestrator {

    private final AudioUploadValidator audioUploadValidator;
    private final SpeechToTextService speechToTextService;
    private final SpeechToTextProperties speechToTextProperties;

    public TranscriptionResult transcribe(
            UUID sessionId,
            UUID questionId,
            MultipartFile file,
            Long audioDurationMs
    ) {
        long start = System.currentTimeMillis();
        long fileSizeBytes = file == null ? 0L : file.getSize();
        String provider = speechToTextProperties.normalizedProvider();
        String model = speechToTextProperties.getModel();

        try {
            audioUploadValidator.validate(file, audioDurationMs);

            TranscriptionResult rawResult = speechToTextService.transcribe(file);
            long resolvedDurationMs = audioDurationMs == null
                    ? rawResult.getDurationMs()
                    : audioDurationMs;

            TranscriptionResult result = TranscriptionResult.builder()
                    .transcript(rawResult.getTranscript())
                    .confidence(rawResult.getConfidence())
                    .language(rawResult.getLanguage())
                    .durationMs(resolvedDurationMs)
                    .build();

            long latencyMs = System.currentTimeMillis() - start;
            logStt(
                    sessionId,
                    questionId,
                    provider,
                    model,
                    fileSizeBytes,
                    result.getDurationMs(),
                    latencyMs,
                    "SUCCESS",
                    "-"
            );

            return result;
        } catch (SpeechException ex) {
            long latencyMs = System.currentTimeMillis() - start;
            logStt(
                    sessionId,
                    questionId,
                    provider,
                    model,
                    fileSizeBytes,
                    audioDurationMs,
                    latencyMs,
                    "FAILURE",
                    ex.getErrorCode().name()
            );
            throw ex;
        } catch (RuntimeException ex) {
            long latencyMs = System.currentTimeMillis() - start;
            logStt(
                    sessionId,
                    questionId,
                    provider,
                    model,
                    fileSizeBytes,
                    audioDurationMs,
                    latencyMs,
                    "FAILURE",
                    SpeechErrorCode.STT_PROVIDER_ERROR.name()
            );
            throw new SpeechException(
                    HttpStatus.BAD_GATEWAY,
                    SpeechErrorCode.STT_PROVIDER_ERROR,
                    "Không thể xử lý giọng nói hiện tại."
            );
        }
    }

    private void logStt(
            UUID sessionId,
            UUID questionId,
            String provider,
            String model,
            long fileSizeBytes,
            Long durationMs,
            long latencyMs,
            String status,
            String errorCode
    ) {
        long sizeKb = Math.max(1L, fileSizeBytes / 1024L);
        log.info(
                "[STT] session={} question={} provider={} model={} fileSizeBytes={} sizeKb={} durationMs={} latencyMs={} status={} errorCode={}",
                sessionId,
                questionId,
                provider,
                model,
                fileSizeBytes,
                sizeKb,
                durationMs,
                latencyMs,
                status,
                errorCode
        );
    }
}
