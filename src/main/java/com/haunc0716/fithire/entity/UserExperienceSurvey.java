package com.haunc0716.fithire.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
        name = "user_experience_surveys",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_user_experience_surveys_user",
                columnNames = "user_id"
        )
)
public class UserExperienceSurvey extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mock_interview_session_id")
    private MockInterviewSession mockInterviewSession;

    @Column(name = "overall_satisfaction", nullable = false)
    private Integer overallSatisfaction;

    @Column(name = "recommendation_likelihood", nullable = false)
    private Integer recommendationLikelihood;

    @Column(name = "cv_analysis_rating")
    private Integer cvAnalysisRating;

    @Column(name = "cv_analysis_usefulness")
    private Integer cvAnalysisUsefulness;

    @Column(name = "mock_interview_rating")
    private Integer mockInterviewRating;

    @Column(name = "mock_interview_usefulness")
    private Integer mockInterviewUsefulness;

    @Column(name = "career_recommendation_rating")
    private Integer careerRecommendationRating;

    @Column(name = "career_recommendation_usefulness")
    private Integer careerRecommendationUsefulness;

    @Column(name = "interface_ease", nullable = false)
    private Integer interfaceEase;

    @Column(name = "feature_discoverability", nullable = false)
    private Integer featureDiscoverability;

    @Column(name = "ai_response_speed", nullable = false)
    private Integer aiResponseSpeed;

    @Column(name = "ai_result_clarity", nullable = false)
    private Integer aiResultClarity;

    @Column(name = "liked_most", columnDefinition = "TEXT")
    private String likedMost;

    @Column(name = "dissatisfaction", columnDefinition = "TEXT")
    private String dissatisfaction;

    @Column(name = "desired_features", columnDefinition = "TEXT")
    private String desiredFeatures;

    @Column(name = "user_segment", length = 80)
    private String userSegment;

    @Column(name = "industry", length = 120)
    private String industry;

    @Column(name = "real_interview_experience", length = 80)
    private String realInterviewExperience;

    @Column(name = "reward_cv_scans", nullable = false)
    private Integer rewardCvScans;
}
