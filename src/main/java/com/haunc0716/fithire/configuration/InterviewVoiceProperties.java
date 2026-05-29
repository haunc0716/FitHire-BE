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
    private String provider;

    private String apiKey = "";

    @NotBlank
    private String speakEndpoint;

    @NotBlank
    private String speakModel;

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
