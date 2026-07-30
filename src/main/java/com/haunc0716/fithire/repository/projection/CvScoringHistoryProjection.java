package com.haunc0716.fithire.repository.projection;

import com.haunc0716.fithire.enums.CvScoringStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public interface CvScoringHistoryProjection {

    UUID getSessionId();

    String getOriginalFileName();

    Integer getOverallScore();

    Integer getScoringVersion();

    CvScoringStatus getStatus();

    String getDetectedDomain();

    Double getDomainConfidence();

    String getAppliedRubric();

    LocalDateTime getCreatedAt();
}
