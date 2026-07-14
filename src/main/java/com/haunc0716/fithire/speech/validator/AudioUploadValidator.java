package com.haunc0716.fithire.speech.validator;

import com.haunc0716.fithire.speech.exception.SpeechErrorCode;
import com.haunc0716.fithire.speech.exception.SpeechException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class AudioUploadValidator {

    private final SpeechAudioValidationProperties properties;

    public void validate(MultipartFile file, Long audioDurationMs) {
        if (file == null || file.isEmpty()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_REQUEST_INVALID,
                    "File audio là bắt buộc."
            );
        }

        Set<String> allowedMimeTypes = properties.getAllowedMimeTypes()
                .stream()
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        String contentType = file.getContentType() == null
                ? ""
                : file.getContentType().trim().toLowerCase(Locale.ROOT);

        if (!isSupportedMimeType(contentType, allowedMimeTypes)) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_UNSUPPORTED_FORMAT,
                    "Định dạng audio không được hỗ trợ."
            );
        }

        if (file.getSize() > properties.maxFileSizeBytes()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_LARGE,
                    "File audio vượt quá dung lượng tối đa."
            );
        }

        if (audioDurationMs == null) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_REQUEST_INVALID,
                    "audioDurationMs là bắt buộc để xác thực độ dài audio."
            );
        }

        if (audioDurationMs < properties.getMinDurationMs()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_SHORT,
                    "Audio quá ngắn để xử lý STT."
            );
        }

        if (audioDurationMs > properties.getMaxDurationMs()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_LARGE,
                    "Audio vượt quá độ dài tối đa cho phép."
            );
        }
    }

    private boolean isSupportedMimeType(String contentType, Set<String> allowedMimeTypes) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }

        for (String allowed : allowedMimeTypes) {
            if (contentType.equals(allowed) || contentType.startsWith(allowed + ";")) {
                return true;
            }
        }
        return false;
    }
}
