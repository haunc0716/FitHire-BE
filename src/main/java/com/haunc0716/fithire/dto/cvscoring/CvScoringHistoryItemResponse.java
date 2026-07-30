package com.haunc0716.fithire.dto.cvscoring;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class CvScoringHistoryItemResponse {

    private UUID sessionId;

    private String originalFileName;

    private Integer overallScore;

    private Integer scoringVersion;

    private String status;

    private String detectedDomain;

    private Double domainConfidence;

    private String appliedRubric;

    private LocalDateTime createdAt;
}
