package com.haunc0716.fithire.dto.mockinterview.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Dữ liệu tạo audio từ văn bản cho phỏng vấn mô phỏng.")
public class MockInterviewTextToSpeechRequest {

    @NotBlank(message = "Nội dung văn bản là bắt buộc.")
    @Size(max = 2000, message = "Nội dung văn bản không được vượt quá 2000 ký tự.")
    @Schema(
            description = "Nội dung văn bản cần chuyển thành giọng nói.",
            example = "Hãy giới thiệu về bản thân bạn"
    )
    private String text;

    @Size(max = 50, message = "Tên giọng đọc không được vượt quá 50 ký tự.")
    @Schema(
            description = "Tên giọng đọc (tùy chọn).",
            example = "alloy"
    )
    private String voice;
}
