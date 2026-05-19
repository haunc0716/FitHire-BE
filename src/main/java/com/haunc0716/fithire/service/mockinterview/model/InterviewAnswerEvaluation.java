package com.haunc0716.fithire.service.mockinterview.model;

public record InterviewAnswerEvaluation(
        Integer contentScore,
        Integer communicationScore,
        Integer technicalScore,
        Integer overallScore,
        String feedback,
        String followUpQuestion
) {
}

