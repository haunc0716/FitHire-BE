package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.dto.mockinterview.request.MockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.dto.mockinterview.response.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface MockInterviewService {

    StartMockInterviewResponse startSession(
            Long userId,
            StartMockInterviewRequest request
    );

    SubmitMockInterviewAnswerResponse submitAnswer(
            Long userId,
            UUID sessionId,
            SubmitMockInterviewAnswerRequest request
    );

    CompleteMockInterviewResponse completeSession(
            Long userId,
            UUID sessionId
    );

    CancelMockInterviewResponse cancelSession(
            Long userId,
            UUID sessionId
    );

    Page<MockInterviewHistoryItemResponse> getHistory(
            Long userId,
            Pageable pageable
    );

    MockInterviewSessionDetailResponse getDetail(
            Long userId,
            UUID sessionId
    );

    MockInterviewFeedbackResponse submitFeedback(
            Long userId,
            UUID sessionId,
            MockInterviewFeedbackRequest request
    );
}
