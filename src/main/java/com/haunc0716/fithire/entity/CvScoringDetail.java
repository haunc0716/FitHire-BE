package com.haunc0716.fithire.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "cv_scoring_details")
public class CvScoringDetail extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private CvScoringSession session;

    private String criteriaKey;

    private String criteriaName;

    private Integer score;

    private Integer maxScore;

    private String languageCode;

    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Column(columnDefinition = "TEXT")
    private String suggestion;
}
