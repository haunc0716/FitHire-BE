package com.haunc0716.fithire.dto.admin.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record AdminUserExperienceSurveyResponse(
        UUID surveyId,
        Long userId,
        String userFullName,
        String userEmail,
        UUID mockInterviewSessionId,
        String interviewType,
        String level,
        Integer interviewScore,
        Integer overallSatisfaction,
        Integer recommendationLikelihood,
        Integer cvAnalysisRating,
        Integer cvAnalysisUsefulness,
        Integer mockInterviewRating,
        Integer mockInterviewUsefulness,
        Integer careerRecommendationRating,
        Integer careerRecommendationUsefulness,
        Integer interfaceEase,
        Integer featureDiscoverability,
        Integer aiResponseSpeed,
        Integer aiResultClarity,
        String likedMost,
        String dissatisfaction,
        String desiredFeatures,
        String userSegment,
        String industry,
        String realInterviewExperience,
        Integer rewardCvScans,
        LocalDateTime createdAt
) {
}
