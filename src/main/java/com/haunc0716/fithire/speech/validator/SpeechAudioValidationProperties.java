package com.haunc0716.fithire.speech.validator;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "ai.stt.validation")
public class SpeechAudioValidationProperties {

    private List<String> allowedMimeTypes = List.of(
            "audio/webm",
            "audio/wav",
            "audio/mpeg",
            "audio/mp4",
            "audio/x-m4a"
    );

    @Min(1)
    private int maxFileSizeMb = 10;

    @Min(1)
    private long minDurationMs = 1000;

    @Min(1)
    private long maxDurationMs = 300_000;

    public long maxFileSizeBytes() {
        return maxFileSizeMb * 1024L * 1024L;
    }
}
