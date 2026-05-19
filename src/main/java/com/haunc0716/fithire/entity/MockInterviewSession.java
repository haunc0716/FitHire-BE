package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.MockInterviewStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "mock_interview_sessions")
public class MockInterviewSession extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 120)
    private String industry;

    @Column(nullable = false, length = 80)
    private String level;

    @Column(nullable = false, length = 80)
    private String interviewType;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String jobDescription;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String cvContent;

    @Column(nullable = false)
    private Integer targetQuestionCount;

    @Column(nullable = false)
    private Integer askedQuestionCount;

    @Column(nullable = false)
    private Integer answeredQuestionCount;

    @Column(nullable = false)
    private Integer recommendedDurationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MockInterviewStatus status;

    @Column(length = 32)
    private String aiProvider;

    @Column(length = 120)
    private String aiModel;

    private Integer overallScore;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String finalSummary;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String strengthsJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String weaknessesJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String recommendationsJson;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String errorMessage;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;
}
