package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewStatus;
import java.util.UUID;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CancelMockInterviewResponse {

    private UUID sessionId;

    private MockInterviewStatus status;

    private Integer answeredQuestionCount;

    private Integer targetQuestionCount;
}
