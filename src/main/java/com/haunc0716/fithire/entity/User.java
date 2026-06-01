package com.haunc0716.fithire.entity;

import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_users_google_id", columnNames = "google_id")
        }
)
@EntityListeners(AuditingEntityListener.class)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "google_id", length = 128)
    private String googleId;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "full_name", nullable = false, length = 255)
    private String fullName;

    @Column(name = "avatar_url", length = 512)
    private String avatarUrl;

    @Column(name = "password_hash", length = 72)
    private String passwordHash;

    @Column(name = "password_reset_token_hash", length = 64)
    private String passwordResetTokenHash;

    @Column(name = "password_reset_expires_at")
    private Instant passwordResetExpiresAt;

    @Column(name = "email_verified")
    private Boolean emailVerified;

    @Column(name = "has_tag", nullable = false)
    private Boolean hasTag;

    @Column(name = "bonus_cv_scans")
    @Builder.Default
    private Integer bonusCvScans = 0;

    @Column(name = "cultural_fit_rewarded")
    @Builder.Default
    private Boolean culturalFitRewarded = false;

    @Column(name = "email_verification_code_hash", length = 64)
    private String emailVerificationCodeHash;

    @Column(name = "email_verification_expires_at")
    private Instant emailVerificationExpiresAt;

    @Column(name = "email_verification_attempts")
    private Integer emailVerificationAttempts;

    @Column(name = "last_verification_sent_at")
    private Instant lastVerificationSentAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserStatus status;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "user")
    private List<CvScoringSession> cvScoringSessions;

    @OneToMany(mappedBy = "user")
    private List<UserTag> userTags;

    @OneToMany(mappedBy = "user")
    private List<AssessmentAttempt> assessmentAttempts;

    @PrePersist
    public void prePersist() {
        if (role == null) {
            role = Role.USER;
        }
        if (status == null) {
            status = UserStatus.INACTIVE;
        }
        if (emailVerified == null) {
            emailVerified = false;
        }
        if (emailVerificationAttempts == null) {
            emailVerificationAttempts = 0;
        }
        if (hasTag == null) {
            hasTag = false;
        }
    }
}
