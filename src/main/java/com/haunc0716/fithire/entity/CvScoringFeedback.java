package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.FeedbackType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "cv_scoring_feedbacks")
public class CvScoringFeedback extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private CvScoringSession session;

    @Enumerated(EnumType.STRING)
    private FeedbackType feedbackType;

    private String languageCode;

    @Column(columnDefinition = "TEXT")
    private String content;
}
