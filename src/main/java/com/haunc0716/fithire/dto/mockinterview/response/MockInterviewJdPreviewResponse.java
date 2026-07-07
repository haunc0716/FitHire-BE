package com.haunc0716.fithire.dto.mockinterview.response;

import java.util.List;
import lombok.Builder;

@Builder
public record MockInterviewJdPreviewResponse(
        boolean valid,
        int questionReadinessScore,
        String detectedPosition,
        String detectedLevel,
        List<String> interviewTopics,
        List<String> detectedResponsibilities,
        List<String> detectedSkills,
        List<String> detectedTechnologies,
        boolean canGenerateSpecificQuestions,
        int estimatedSpecificQuestionCount,
        List<String> missingFields,
        String reason,
        String suggestedFix
) {
}
