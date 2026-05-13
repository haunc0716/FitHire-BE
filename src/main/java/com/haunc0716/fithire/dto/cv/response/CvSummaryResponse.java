package com.haunc0716.fithire.dto.cv.response;

import com.haunc0716.fithire.entity.Cv;
import com.haunc0716.fithire.enums.CvStatus;
import java.time.Instant;
import lombok.Builder;

@Builder
public record CvSummaryResponse(
        Long id,
        String sourceUrl,
        String targetObject,
        CvStatus status,
        Instant parsedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static CvSummaryResponse from(Cv cv) {
        return CvSummaryResponse.builder()
                .id(cv.getId())
                .sourceUrl(cv.getSourceUrl())
                .targetObject(cv.getTargetObject())
                .status(cv.getStatus())
                .parsedAt(cv.getParsedAt())
                .createdAt(cv.getCreatedAt())
                .updatedAt(cv.getUpdatedAt())
                .build();
    }
}
