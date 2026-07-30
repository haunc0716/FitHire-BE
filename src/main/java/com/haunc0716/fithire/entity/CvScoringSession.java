package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.CvScoringStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "cv_scoring_sessions")
public class CvScoringSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private String originalFileName;

    private String fileType;

    @Column(columnDefinition = "TEXT")
    private String extractedText;

    @Column(columnDefinition = "TEXT")
    private String jobDescription;

    @Column(columnDefinition = "TEXT")
    private String analysisJson;

    @Column
    private Integer scoringVersion = 1;

    private Integer overallScore;

    private String aiProvider;

    private String aiModel;

    private String detectedDomain;

    private String detectedLanguage;

    private Double domainConfidence;

    private String appliedRubric;

    @Enumerated(EnumType.STRING)
    private CvScoringStatus status;

    @Column(columnDefinition = "TEXT")
    private String errorMessage;
}
