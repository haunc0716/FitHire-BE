package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.cv.gemini")
public class CvGeminiProperties {

    private String apiKey = "";

    @NotBlank
    private String endpoint = "https://generativelanguage.googleapis.com/v1beta/models";

    @NotBlank
    private String model = "gemini-2.0-flash";

    @Min(1)
    private int maxTokens = 2500;

    private double temperature = 0.1;

    @Min(1000)
    private int timeoutMs = 30000;

    @Min(0)
    private int maxRetries = 2;

    @Min(1)
    private int rateLimitPerSecond = 4;

    @DecimalMin("0.0")
    private BigDecimal inputCostPer1kTokens = BigDecimal.ZERO;

    @DecimalMin("0.0")
    private BigDecimal outputCostPer1kTokens = BigDecimal.ZERO;
}
