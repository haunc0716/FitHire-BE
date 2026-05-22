package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.interview.voice")
public class InterviewVoiceProperties {

    private boolean enabled = true;

    @NotBlank
    private String provider = "nexai";

    private String apiKey = "";

    @NotBlank
    private String transcribeEndpoint = "https://nexai.newdev.net/api/v1/audio/transcriptions";

    @NotBlank
    private String transcribeModel = "whisper-1";

    private String transcribeLanguage = "vi";

    @NotBlank
    private String transcribeResponseFormat = "verbose_json";

    @NotBlank
    private String speakEndpoint = "https://nexai.newdev.net/api/v1/audio/speech";

    @NotBlank
    private String speakModel = "gpt-4o-mini-tts";

    @NotBlank
    private String speakVoice = "alloy";

    @NotBlank
    private String speakFormat = "mp3";

    @DecimalMin("0.25")
    @DecimalMax("4.0")
    private double speakSpeed = 1.0;

    @Min(1)
    private int maxInputTextLength = 2000;

    @Min(1)
    private int maxAudioUploadMb = 25;

    @Min(1000)
    private int timeoutMs = 45000;

    @Min(0)
    private int maxRetries = 1;

    @Min(1)
    private int rateLimitPerSecond = 2;

    @NotBlank
    private String storageRootDir = "uploads/mock-interview-audio";
}
