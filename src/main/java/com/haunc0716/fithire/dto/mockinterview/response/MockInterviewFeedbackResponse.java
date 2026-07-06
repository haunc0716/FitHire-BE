package com.haunc0716.fithire.dto.mockinterview.response;

import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Builder;

@Builder
public record MockInterviewFeedbackResponse(
        UUID feedbackId,
        UUID sessionId,
        Integer overallRating,
        Integer realismRating,
        Integer questionQualityRating,
        Integer aiFeedbackRating,
        String likedMost,
        String improvementSuggestion,
        String additionalComment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
