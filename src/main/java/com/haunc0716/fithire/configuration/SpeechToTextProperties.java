package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Locale;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "ai.stt")
public class SpeechToTextProperties {

    private boolean enabled = true;

    @NotBlank
    @Pattern(
            regexp = "(?i)openai",
            message = "ai.stt.provider currently supports only 'openai'."
    )
    private String provider = "openai";

    private String apiKey = "";

    @NotBlank
    private String endpoint = "https://api.openai.com/v1/audio/transcriptions";

    @NotBlank
    private String model = "whisper-1";

    private String language = "vi";

    @NotBlank
    private String responseFormat = "verbose_json";

    @Min(1000)
    private int timeoutMs = 45000;

    @Min(0)
    private int maxRetries = 1;

    @Min(1)
    private int rateLimitPerSecond = 2;

    public String normalizedProvider() {
        if (provider == null || provider.isBlank()) {
            return "";
        }
        return provider.trim().toLowerCase(Locale.ROOT);
    }
}
