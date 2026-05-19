package com.haunc0716.fithire.dto.mockinterview.request;

import com.haunc0716.fithire.enums.MockInterviewInputType;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.util.UUID;

@Data
public class SubmitMockInterviewAnswerRequest {

    @NotNull(message = "questionId is required.")
    private UUID questionId;

    @NotBlank(message = "answerText is required.")
    private String answerText;

    private MockInterviewInputType inputType;

    @DecimalMin(value = "60.0", message = "speechRateWpm must be >= 60.")
    @DecimalMax(value = "250.0", message = "speechRateWpm must be <= 250.")
    private Double speechRateWpm;

    @Min(value = 0, message = "fillerWordCount must be >= 0.")
    @Max(value = 200, message = "fillerWordCount must be <= 200.")
    private Integer fillerWordCount;

    @Min(value = 0, message = "vocalToneScore must be >= 0.")
    @Max(value = 100, message = "vocalToneScore must be <= 100.")
    private Integer vocalToneScore;

    @Min(value = 0, message = "intonationScore must be >= 0.")
    @Max(value = 100, message = "intonationScore must be <= 100.")
    private Integer intonationScore;
}

