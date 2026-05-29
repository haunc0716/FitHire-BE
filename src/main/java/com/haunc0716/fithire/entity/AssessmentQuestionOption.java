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
        name = "assessment_question_options",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_assessment_options_question_label", columnNames = {"question_id", "option_label"})
        }
)
public class AssessmentQuestionOption extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "question_id", nullable = false)
    private AssessmentQuestion question;

    @Column(name = "option_label", nullable = false, length = 10)
    private String optionLabel;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CultureType cultureType;

    @Column(nullable = false)
    private Integer scoreValue = 1;
}
