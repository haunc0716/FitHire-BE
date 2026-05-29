package com.haunc0716.fithire.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(
        name = "assessment_questions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_assessment_questions_code", columnNames = "code")
        }
)
public class AssessmentQuestion extends BaseEntity {

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private Integer displayOrder;

    @Column(nullable = false)
    private Boolean active = true;
}
