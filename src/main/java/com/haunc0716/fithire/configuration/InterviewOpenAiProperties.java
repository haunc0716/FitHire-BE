package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.interview.openai")
public class InterviewOpenAiProperties {

    private String apiKey = "";

    @NotBlank
    private String endpoint = "https://nexai.newdev.net/api/v1/chat/completions";

    @NotBlank
    private String model = "gpt-4o-mini";

    @Min(1)
    private int maxTokens = 1500;

    private double temperature = 0.2;

    @Min(1000)
    private int timeoutMs = 30000;

    @Min(0)
    private int maxRetries = 2;

    @Min(1)
    private int rateLimitPerSecond = 3;

    @DecimalMin("0.0")
    private BigDecimal inputCostPer1kTokens = BigDecimal.ZERO;

    @DecimalMin("0.0")
    private BigDecimal outputCostPer1kTokens = BigDecimal.ZERO;
}
