package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.interview.ai")
public class InterviewAiProperties {

    @NotBlank
    private String provider = "openai";
}
