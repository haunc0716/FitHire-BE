package com.haunc0716.fithire.repository.projection;

import java.util.UUID;

public interface CvScoringSessionSummaryProjection {

    UUID getId();

    Long getUserId();

    Integer getOverallScore();

    Integer getScoringVersion();

    String getDetectedDomain();

    Double getDomainConfidence();

    String getAppliedRubric();
}
