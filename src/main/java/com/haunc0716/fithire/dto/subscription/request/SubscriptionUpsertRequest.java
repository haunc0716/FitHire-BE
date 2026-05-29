package com.haunc0716.fithire.dto.subscription.request;

import com.haunc0716.fithire.enums.BillingType;
import com.haunc0716.fithire.enums.SubscriptionStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

public record SubscriptionUpsertRequest(
        @NotBlank(message = "Mã gói là bắt buộc.")
        @Size(max = 64, message = "Mã gói tối đa 64 ký tự.")
        String code,

        @NotBlank(message = "Tên gói là bắt buộc.")
        @Size(max = 120, message = "Tên gói tối đa 120 ký tự.")
        String name,

        @Size(max = 500, message = "Mô tả tối đa 500 ký tự.")
        String description,

        @NotNull(message = "Giá là bắt buộc.")
        @PositiveOrZero(message = "Giá phải lớn hơn hoặc bằng 0.")
        Long price,

        @PositiveOrZero(message = "Giá ưu đãi phải lớn hơn hoặc bằng 0.")
        Long introPrice,

        @Positive(message = "Số tháng ưu đãi phải lớn hơn 0.")
        Integer introDurationMonths,

        @NotBlank(message = "Tiền tệ là bắt buộc.")
        @Size(min = 3, max = 10, message = "Mã tiền tệ phải từ 3 đến 10 ký tự.")
        String currency,

        @NotNull(message = "Loại thanh toán là bắt buộc.")
        BillingType billingType,

        @Positive(message = "Thời hạn gói phải lớn hơn 0 ngày.")
        Integer durationDays,

        @PositiveOrZero(message = "Tier level phải lớn hơn hoặc bằng 0.")
        Integer tierLevel,

        @NotNull(message = "Trạng thái gói là bắt buộc.")
        SubscriptionStatus status,

        @NotNull(message = "Thứ tự hiển thị là bắt buộc.")
        @PositiveOrZero(message = "Thứ tự hiển thị phải lớn hơn hoặc bằng 0.")
        Integer displayOrder,

        @Size(max = 120, message = "Nhãn hiển thị tối đa 120 ký tự.")
        String badgeLabel,

        @NotNull(message = "Cờ nổi bật là bắt buộc.")
        Boolean highlighted,

        List<SubscriptionFeatureUpsertRequest> features
) {
}
