package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.MockInterviewQuestionSource;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "mock_interview_questions")
public class MockInterviewQuestion extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private MockInterviewSession session;

    @Column(nullable = false)
    private Integer questionOrder;

    @Lob
    @Column(nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(length = 50)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MockInterviewQuestionSource source;

    @Column(nullable = false)
    private Boolean answered;

    private LocalDateTime askedAt;
}

