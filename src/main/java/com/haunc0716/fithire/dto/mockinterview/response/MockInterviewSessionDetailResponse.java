package com.haunc0716.fithire.dto.mockinterview.response;

import com.haunc0716.fithire.enums.MockInterviewStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class MockInterviewSessionDetailResponse {

    private UUID sessionId;

    private String industry;

    private String level;

    private String interviewType;

    private String jd;

    private String cvText;

    private MockInterviewStatus status;

    private Integer targetQuestionCount;

    private Integer askedQuestionCount;

    private Integer answeredQuestionCount;

    private Integer recommendedDurationMinutes;

    private LocalDateTime startedAt;

    private LocalDateTime completedAt;

    private List<MockInterviewDetailQaResponse> qaItems;

    private MockInterviewFinalReportResponse finalReport;
}

