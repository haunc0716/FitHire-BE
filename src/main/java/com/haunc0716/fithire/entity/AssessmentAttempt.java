package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.AssessmentStatus;
import com.haunc0716.fithire.enums.CultureType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "assessment_attempts")
public class AssessmentAttempt extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private LocalDateTime startedAt;

    private LocalDateTime submittedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CultureType resultPrimary;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private CultureType resultSecondary;

    @Column(nullable = false)
    private Boolean hybridProfile = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AssessmentStatus status = AssessmentStatus.IN_PROGRESS;

    @Column(columnDefinition = "TEXT")
    private String resultJson;
}
