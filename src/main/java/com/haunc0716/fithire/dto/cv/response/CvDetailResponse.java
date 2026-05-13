package com.haunc0716.fithire.dto.cv.response;

import com.haunc0716.fithire.entity.Cv;
import com.haunc0716.fithire.enums.CvStatus;
import java.time.Instant;
import lombok.Builder;

@Builder
public record CvDetailResponse(
        Long id,
        Long userId,
        String sourceUrl,
        String targetObject,
        CvStatus status,
        String aiResultJson,
        String errorMessage,
        Instant parsedAt,
        Instant createdAt,
        Instant updatedAt
) {
    public static CvDetailResponse from(Cv cv) {
        return CvDetailResponse.builder()
                .id(cv.getId())
                .userId(cv.getUser() != null ? cv.getUser().getId() : null)
                .sourceUrl(cv.getSourceUrl())
                .targetObject(cv.getTargetObject())
                .status(cv.getStatus())
                .aiResultJson(cv.getAiResultJson())
                .errorMessage(cv.getErrorMessage())
                .parsedAt(cv.getParsedAt())
                .createdAt(cv.getCreatedAt())
                .updatedAt(cv.getUpdatedAt())
                .build();
    }
}
