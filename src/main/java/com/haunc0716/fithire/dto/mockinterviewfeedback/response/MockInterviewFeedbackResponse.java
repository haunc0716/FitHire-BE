package com.haunc0716.fithire.dto.mockinterviewfeedback.response;

import com.haunc0716.fithire.enums.MockInterviewFeedbackStatus;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.UUID;

@Value
@Builder
public class MockInterviewFeedbackResponse {
    UUID id;
    UUID interviewId;
    Long userId;
    Integer rating;
    MockInterviewFeedbackStatus status;
    String comment;
    Boolean isDeleted;
    LocalDateTime createdAt;
    LocalDateTime updatedAt;
}
