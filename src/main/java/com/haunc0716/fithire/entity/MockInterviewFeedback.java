package com.haunc0716.fithire.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
        name = "mock_interview_feedbacks",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_mock_interview_feedbacks_session",
                columnNames = "session_id"
        )
)
public class MockInterviewFeedback extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private MockInterviewSession session;

    @Column(name = "overall_rating", nullable = false)
    private Integer overallRating;

    @Column(name = "realism_rating", nullable = false)
    private Integer realismRating;

    @Column(name = "question_quality_rating", nullable = false)
    private Integer questionQualityRating;

    @Column(name = "ai_feedback_rating", nullable = false)
    private Integer aiFeedbackRating;

    @Column(name = "liked_most", columnDefinition = "TEXT")
    private String likedMost;

    @Column(name = "improvement_suggestion", columnDefinition = "TEXT")
    private String improvementSuggestion;

    @Column(name = "additional_comment", columnDefinition = "TEXT")
    private String additionalComment;
}
