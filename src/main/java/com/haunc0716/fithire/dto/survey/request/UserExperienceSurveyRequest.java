package com.haunc0716.fithire.dto.survey.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UserExperienceSurveyRequest(
        UUID mockInterviewSessionId,

        @NotNull(message = "Vui lòng đánh giá mức độ hài lòng chung.")
        @Min(value = 1, message = "Mức độ hài lòng phải từ 1 đến 5.")
        @Max(value = 5, message = "Mức độ hài lòng phải từ 1 đến 5.")
        Integer overallSatisfaction,

        @NotNull(message = "Vui lòng đánh giá khả năng giới thiệu FitHire.")
        @Min(value = 1, message = "Mức độ giới thiệu phải từ 1 đến 5.")
        @Max(value = 5, message = "Mức độ giới thiệu phải từ 1 đến 5.")
        Integer recommendationLikelihood,

        @Min(1) @Max(5) Integer cvAnalysisRating,
        @Min(1) @Max(5) Integer cvAnalysisUsefulness,
        @Min(1) @Max(5) Integer mockInterviewRating,
        @Min(1) @Max(5) Integer mockInterviewUsefulness,
        @Min(1) @Max(5) Integer careerRecommendationRating,
        @Min(1) @Max(5) Integer careerRecommendationUsefulness,

        @NotNull(message = "Vui lòng đánh giá mức độ dễ sử dụng giao diện.")
        @Min(value = 1, message = "Điểm dễ sử dụng phải từ 1 đến 5.")
        @Max(value = 5, message = "Điểm dễ sử dụng phải từ 1 đến 5.")
        Integer interfaceEase,

        @NotNull(message = "Vui lòng đánh giá mức độ dễ tìm chức năng.")
        @Min(value = 1, message = "Điểm dễ tìm chức năng phải từ 1 đến 5.")
        @Max(value = 5, message = "Điểm dễ tìm chức năng phải từ 1 đến 5.")
        Integer featureDiscoverability,

        @NotNull(message = "Vui lòng đánh giá tốc độ phản hồi AI.")
        @Min(value = 1, message = "Điểm tốc độ AI phải từ 1 đến 5.")
        @Max(value = 5, message = "Điểm tốc độ AI phải từ 1 đến 5.")
        Integer aiResponseSpeed,

        @NotNull(message = "Vui lòng đánh giá mức độ dễ hiểu kết quả AI.")
        @Min(value = 1, message = "Điểm dễ hiểu kết quả AI phải từ 1 đến 5.")
        @Max(value = 5, message = "Điểm dễ hiểu kết quả AI phải từ 1 đến 5.")
        Integer aiResultClarity,

        @Size(max = 2000) String likedMost,
        @Size(max = 2000) String dissatisfaction,
        @Size(max = 2000) String desiredFeatures,
        @Size(max = 80) String userSegment,
        @Size(max = 120) String industry,
        @Size(max = 80) String realInterviewExperience
) {
}
