package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.CultureType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
        name = "assessment_answers",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_assessment_answers_attempt_question", columnNames = {"attempt_id", "question_id"})
        }
)
public class AssessmentAnswer extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attempt_id", nullable = false)
    private AssessmentAttempt attempt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private AssessmentQuestion question;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "selected_option_id", nullable = false)
    private AssessmentQuestionOption selectedOption;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CultureType mappedCulture;

    @Column(nullable = false)
    private Integer scoreDelta = 1;
}
