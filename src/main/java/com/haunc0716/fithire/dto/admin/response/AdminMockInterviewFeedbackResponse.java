package com.haunc0716.fithire.dto.admin.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminMockInterviewFeedbackResponse(
        UUID feedbackId,
        UUID sessionId,
        Long userId,
        String userFullName,
        String userEmail,
        String interviewType,
        String level,
        Integer overallScore,
        Integer overallRating,
        Integer realismRating,
        Integer questionQualityRating,
        Integer aiFeedbackRating,
        String likedMost,
        String improvementSuggestion,
        String additionalComment,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
