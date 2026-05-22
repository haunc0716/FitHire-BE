package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewInputType;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class MockInterviewDetailQaResponse {

    private UUID questionId;

    private Integer questionOrder;

    private String questionText;

    private String category;

    private String answerText;

    private MockInterviewInputType inputType;

    private Integer contentScore;

    private Integer communicationScore;

    private Integer technicalScore;

    private Integer overallScore;

    private String feedback;

    private String followUpQuestion;

    private String audioUrl;

    private Long audioDurationMs;

    private String audioMimeType;
}
