package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.MockInterviewInputType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "mock_interview_answers")
public class MockInterviewAnswer extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private MockInterviewSession session;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private MockInterviewQuestion question;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MockInterviewInputType inputType;

    @Lob
    @Column(nullable = false, columnDefinition = "TEXT")
    private String answerText;

    private Integer answerWordCount;

    private Double speechRateWpm;

    private Integer fillerWordCount;

    private Integer vocalToneScore;

    private Integer intonationScore;

    @Column(length = 512)
    private String audioStorageKey;

    @Column(length = 512)
    private String audioUrl;

    @Column(length = 120)
    private String audioMimeType;

    @Column(length = 255)
    private String audioOriginalFileName;

    private Long audioSizeBytes;

    private Long audioDurationMs;

    private Double transcriptConfidence;

    @Column(length = 40)
    private String sttProvider;

    @Column(length = 120)
    private String sttModel;

    private Integer contentScore;

    private Integer communicationScore;

    private Integer technicalScore;

    private Integer overallScore;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String feedback;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String followUpQuestion;
}
