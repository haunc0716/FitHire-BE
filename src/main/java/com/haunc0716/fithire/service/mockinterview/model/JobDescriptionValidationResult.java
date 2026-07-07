package com.haunc0716.fithire.service.mockinterview.model;

import java.util.List;

public record JobDescriptionValidationResult(
        boolean valid,
        int questionReadinessScore,
        String detectedPosition,
        String detectedLevel,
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
