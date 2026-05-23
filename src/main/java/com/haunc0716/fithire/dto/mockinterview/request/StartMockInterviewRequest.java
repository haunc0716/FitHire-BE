package com.haunc0716.fithire.dto.mockinterview.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "Payload dùng để khởi tạo phiên phỏng vấn mô phỏng.")
public class StartMockInterviewRequest {

    @Schema(
            description = "Cấp độ ứng tuyển. Tùy chọn; nếu bỏ trống hệ thống sẽ dùng mặc định.",
            example = "Middle"
    )
    private String level;

    @Schema(
            description = "Loại phỏng vấn mong muốn. Tùy chọn; nếu bỏ trống hệ thống sẽ dùng mặc định.",
            example = "mixed"
    )
    private String interviewType;

    @Schema(
            description = "Nội dung mô tả công việc (JD). Đây là trường bắt buộc để AI tạo câu hỏi.",
            example = "Tuyển Frontend Developer, yêu cầu React, TypeScript, tối ưu hiệu năng và làm việc nhóm tốt."
    )
    @NotBlank(message = "JD là bắt buộc.")
    private String jd;

    @Schema(
            description = "Số lượng câu hỏi mục tiêu cho phiên phỏng vấn (từ 4 đến 8).",
            example = "4"
    )
    @Min(value = 4, message = "Số lượng câu hỏi phải lớn hơn hoặc bằng 4.")
    @Max(value = 8, message = "Số lượng câu hỏi phải nhỏ hơn hoặc bằng 8.")
    private Integer questionCount;
}
