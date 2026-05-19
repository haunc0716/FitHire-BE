package com.haunc0716.fithire.dto.mockinterview.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class StartMockInterviewRequest {

    @NotBlank(message = "industry is required.")
    private String industry;

    @NotBlank(message = "level is required.")
    private String level;

    @NotBlank(message = "interviewType is required.")
    private String interviewType;

    private String jd;

    private String cvText;

    @Min(value = 4, message = "questionCount must be >= 4.")
    @Max(value = 8, message = "questionCount must be <= 8.")
    private Integer questionCount;
}

