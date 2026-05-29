package com.haunc0716.fithire.dto.common.response;

import lombok.Builder;

import java.time.Instant;
@Builder
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        String code
) {
}
