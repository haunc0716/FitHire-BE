package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
}
