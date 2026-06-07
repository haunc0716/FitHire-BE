package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.mockinterviewfeedback.request.CreateMockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterviewfeedback.request.UpdateMockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterviewfeedback.response.MockInterviewFeedbackResponse;
import com.haunc0716.fithire.dto.mockinterviewfeedback.response.MockInterviewFeedbackSummaryResponse;

import java.util.List;
import java.util.UUID;

public interface MockInterviewFeedbackService {

    MockInterviewFeedbackResponse create(Long userId, CreateMockInterviewFeedbackRequest request);

    MockInterviewFeedbackResponse update(Long userId, UUID id, UpdateMockInterviewFeedbackRequest request);

    MockInterviewFeedbackResponse getById(Long userId, UUID id);

    List<MockInterviewFeedbackResponse> getAll(Long userId);

    List<MockInterviewFeedbackSummaryResponse> getAllFeedback();

    void delete(Long userId, UUID id);
}
