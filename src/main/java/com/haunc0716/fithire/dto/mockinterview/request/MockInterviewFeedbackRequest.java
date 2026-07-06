package com.haunc0716.fithire.dto.mockinterview.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MockInterviewFeedbackRequest(
        @NotNull
        @Min(1)
        @Max(5)
        Integer overallRating,

        @NotNull
        @Min(1)
        @Max(5)
        Integer realismRating,

        @NotNull
        @Min(1)
        @Max(5)
        Integer questionQualityRating,

        @NotNull
        @Min(1)
        @Max(5)
        Integer aiFeedbackRating,

        @Size(max = 2000)
        String likedMost,

        @Size(max = 2000)
        String improvementSuggestion,

        @Size(max = 2000)
        String additionalComment
) {
}
