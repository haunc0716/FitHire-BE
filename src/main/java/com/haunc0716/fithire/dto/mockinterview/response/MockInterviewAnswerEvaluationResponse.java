package com.haunc0716.fithire.dto.mockinterview.response;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MockInterviewAnswerEvaluationResponse {

    private Integer contentScore;

    private Integer communicationScore;

    private Integer technicalScore;

    private Integer overallScore;

    private String feedback;

    private String followUpQuestion;
}

