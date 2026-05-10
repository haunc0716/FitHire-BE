package com.haunc0716.fithire.dto.user.request;

import com.haunc0716.fithire.enums.UserStatus;
import jakarta.validation.constraints.NotNull;

public record AdminUserStatusUpdateRequest(
        @NotNull(message = "status là bắt buộc")
        UserStatus status
) {
}
