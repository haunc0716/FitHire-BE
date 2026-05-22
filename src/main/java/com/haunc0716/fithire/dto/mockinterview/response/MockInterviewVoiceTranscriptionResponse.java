package com.haunc0716.fithire.dto.mockinterview.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Kết quả STT cho câu trả lời bằng giọng nói.")
public class MockInterviewVoiceTranscriptionResponse {

    private String transcript;

    private Double transcriptConfidence;

    private String sttProvider;

    private String sttModel;
}
