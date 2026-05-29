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
                    "File audio la bat buoc."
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
                    "Dinh dang audio khong duoc ho tro."
            );
        }

        if (file.getSize() > properties.maxFileSizeBytes()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_LARGE,
                    "File audio vuot qua dung luong toi da."
            );
        }

        if (audioDurationMs == null) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_REQUEST_INVALID,
                    "audioDurationMs la bat buoc de xac thuc do dai audio."
            );
        }

        if (audioDurationMs < properties.getMinDurationMs()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_SHORT,
                    "Audio qua ngan de xu ly STT."
            );
        }

        if (audioDurationMs > properties.getMaxDurationMs()) {
            throw new SpeechException(
                    HttpStatus.BAD_REQUEST,
                    SpeechErrorCode.STT_AUDIO_TOO_LARGE,
                    "Audio vuot qua do dai toi da cho phep."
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
