package com.haunc0716.fithire.dto.mockinterviewfeedback.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class CreateMockInterviewFeedbackRequest {

    @NotNull
    private UUID interviewId;

    @NotNull
    @Min(1)
    @Max(5)
    private Integer rating;

    private String comment;
}
