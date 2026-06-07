package com.haunc0716.fithire.dto.mockinterviewfeedback.response;

import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.UUID;

@Value
@Builder
public class MockInterviewFeedbackSummaryResponse {
    UUID id;
    String fullName;
    String avatarUrl;
    String comment;
    Integer rating;
    LocalDateTime createdAt;
}
