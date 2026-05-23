package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewQuestionSource;
import lombok.Builder;
import lombok.Data;

import java.util.UUID;

@Data
@Builder
public class MockInterviewQuestionResponse {

    private UUID questionId;

    private Integer questionOrder;

    private String questionText;

    private String category;

    private MockInterviewQuestionSource source;
}

