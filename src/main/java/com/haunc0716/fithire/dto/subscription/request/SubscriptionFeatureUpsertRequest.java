package com.haunc0716.fithire.dto.subscription.request;

import com.haunc0716.fithire.enums.FeatureCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubscriptionFeatureUpsertRequest(
        @NotNull(message = "Mã tính năng là bắt buộc.")
        FeatureCode featureCode,

        @Size(max = 50, message = "Giới hạn hiển thị tối đa 50 ký tự.")
        String displayLimit,

        @Size(max = 500, message = "Mô tả tính năng tối đa 500 ký tự.")
        String featureDescription,

        Boolean unlimited
) {
}
