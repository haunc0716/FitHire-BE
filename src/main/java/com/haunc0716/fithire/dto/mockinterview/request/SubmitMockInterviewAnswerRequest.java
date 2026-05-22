package com.haunc0716.fithire.dto.mockinterview.request;

import com.haunc0716.fithire.enums.MockInterviewInputType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.Data;

@Data
@Schema(description = "Payload gửi câu trả lời cho một câu hỏi trong phiên phỏng vấn.")
public class SubmitMockInterviewAnswerRequest {

    @Schema(
            description = "ID của câu hỏi đang cần trả lời.",
            example = "f3ad5d8a-4b2d-4f9f-bc51-cfc35d7a778f"
    )
    @NotNull(message = "questionId là bắt buộc.")
    private UUID questionId;

    @Schema(
            description = "Nội dung câu trả lời của người dùng.",
            example = "Trong dự án gần nhất, tôi tối ưu bundle bằng code-splitting và lazy loading."
    )
    @NotBlank(message = "Nội dung câu trả lời là bắt buộc.")
    private String answerText;

    @Schema(
            description = "Loại đầu vào câu trả lời: TEXT hoặc VOICE_TRANSCRIPT.",
            example = "TEXT"
    )
    private MockInterviewInputType inputType;

    @Schema(
            description = "Tốc độ nói (60 đến 250 từ/phút), thường dùng cho câu trả lời giọng nói.",
            example = "130"
    )
    @DecimalMin(value = "60.0", message = "Tốc độ nói phải lớn hơn hoặc bằng 60 từ/phút.")
    @DecimalMax(value = "250.0", message = "Tốc độ nói phải nhỏ hơn hoặc bằng 250 từ/phút.")
    private Double speechRateWpm;

    @Schema(
            description = "Số lượng từ đệm ước tính trong câu trả lời.",
            example = "6"
    )
    @Min(value = 0, message = "Số lượng từ đệm phải lớn hơn hoặc bằng 0.")
    @Max(value = 200, message = "Số lượng từ đệm phải nhỏ hơn hoặc bằng 200.")
    private Integer fillerWordCount;

    @Schema(
            description = "Điểm chất giọng (0-100), do hệ thống hoặc client tính trước khi gửi.",
            example = "78"
    )
    @Min(value = 0, message = "Điểm chất giọng phải lớn hơn hoặc bằng 0.")
    @Max(value = 100, message = "Điểm chất giọng phải nhỏ hơn hoặc bằng 100.")
    private Integer vocalToneScore;

    @Schema(
            description = "Điểm ngữ điệu (0-100), do hệ thống hoặc client tính trước khi gửi.",
            example = "75"
    )
    @Min(value = 0, message = "Điểm ngữ điệu phải lớn hơn hoặc bằng 0.")
    @Max(value = 100, message = "Điểm ngữ điệu phải nhỏ hơn hoặc bằng 100.")
    private Integer intonationScore;

    @Schema(
            description = "Khóa lưu trữ của file audio câu trả lời đã lưu trên backend.",
            example = "mock-interview/42/session-abc/question-def/20260521_101500_123.webm"
    )
    @Size(max = 512, message = "audioStorageKey không vượt quá 512 ký tự.")
    private String audioStorageKey;

    @Schema(
            description = "URL phát lại audio câu trả lời của người dùng.",
            example = "/api/mock-interview/answers/9a589ca9-2f58-4c20-a95d-3f3ad2b4dc2a/audio"
    )
    @Size(max = 512, message = "audioUrl không vượt quá 512 ký tự.")
    private String audioUrl;

    @Schema(
            description = "Định dạng MIME của file audio gốc.",
            example = "audio/webm"
    )
    @Size(max = 120, message = "audioMimeType không vượt quá 120 ký tự.")
    private String audioMimeType;

    @Schema(
            description = "Tên file audio gốc."
    )
    @Size(max = 255, message = "audioOriginalFileName không vượt quá 255 ký tự.")
    private String audioOriginalFileName;

    @Schema(
            description = "Kích thước file audio (bytes).",
            example = "245188"
    )
    @Min(value = 1, message = "audioSizeBytes phải lớn hơn 0.")
    private Long audioSizeBytes;

    @Schema(
            description = "Thời lượng audio theo milliseconds.",
            example = "28500"
    )
    @Min(value = 1, message = "audioDurationMs phải lớn hơn 0.")
    private Long audioDurationMs;

    @Schema(
            description = "Độ tin cậy transcript từ STT (0.0 - 1.0).",
            example = "0.93"
    )
    @DecimalMin(value = "0.0", message = "transcriptConfidence phải từ 0.0 đến 1.0.")
    @DecimalMax(value = "1.0", message = "transcriptConfidence phải từ 0.0 đến 1.0.")
    private Double transcriptConfidence;

    @Schema(
            description = "Nhà cung cấp STT đã dùng để chuyển giọng nói thành văn bản.",
            example = "NEXAI"
    )
    @Size(max = 40, message = "sttProvider không vượt quá 40 ký tự.")
    private String sttProvider;

    @Schema(
            description = "Mô hình STT đã dùng.",
            example = "whisper-1"
    )
    @Size(max = 120, message = "sttModel không vượt quá 120 ký tự.")
    private String sttModel;
}
