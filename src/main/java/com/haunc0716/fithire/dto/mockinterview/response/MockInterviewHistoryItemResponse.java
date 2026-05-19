package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class MockInterviewHistoryItemResponse {

    private UUID sessionId;

    private String industry;

    private String level;

    private String interviewType;

    private MockInterviewStatus status;

    private Integer overallScore;

    private Integer answeredQuestionCount;

    private Integer targetQuestionCount;

    private LocalDateTime createdAt;

    private LocalDateTime completedAt;
}

