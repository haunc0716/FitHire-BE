package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewStatus;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class SubmitMockInterviewAnswerResponse {

    private UUID sessionId;

    private MockInterviewStatus status;

    private Integer answeredQuestionCount;

    private Integer targetQuestionCount;

    private String submittedAnswerText;

    private MockInterviewAnswerEvaluationResponse evaluation;

    private MockInterviewQuestionResponse nextQuestion;

    private MockInterviewFinalReportResponse finalReport;
}
