package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewStatus;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class StartMockInterviewResponse {

    private UUID sessionId;

    private MockInterviewStatus status;

    private Integer targetQuestionCount;

    private Integer recommendedDurationMinutes;

    private MockInterviewQuestionResponse nextQuestion;
}

