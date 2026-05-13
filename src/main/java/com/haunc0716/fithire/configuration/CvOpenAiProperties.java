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
@ConfigurationProperties(prefix = "app.cv.openai")
public class CvOpenAiProperties {

    @NotBlank
    private String apiKey = "";

    @NotBlank
    private String endpoint = "https://api.openai.com/v1/chat/completions";

    @NotBlank
    private String model = "gpt-4o-mini";

    @Min(1)
    private int maxTokens = 2500;

    private double temperature = 0.1;
}
