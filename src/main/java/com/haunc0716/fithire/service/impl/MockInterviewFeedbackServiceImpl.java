package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.mockinterviewfeedback.request.CreateMockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterviewfeedback.request.UpdateMockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterviewfeedback.response.MockInterviewFeedbackResponse;
import com.haunc0716.fithire.dto.mockinterviewfeedback.response.MockInterviewFeedbackSummaryResponse;
import com.haunc0716.fithire.entity.MockInterviewFeedback;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.MockInterviewFeedbackStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.MockInterviewFeedbackRepository;
import com.haunc0716.fithire.repository.MockInterviewSessionRepository;
import com.haunc0716.fithire.repository.UserRepository;
import com.haunc0716.fithire.service.MockInterviewFeedbackService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MockInterviewFeedbackServiceImpl implements MockInterviewFeedbackService {

    private final MockInterviewFeedbackRepository feedbackRepository;
    private final MockInterviewSessionRepository sessionRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public MockInterviewFeedbackResponse create(Long userId, CreateMockInterviewFeedbackRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        MockInterviewSession session = sessionRepository.findById(request.getInterviewId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Mock interview session not found."));

        MockInterviewFeedback feedback = new MockInterviewFeedback();
        feedback.setUser(user);
        feedback.setInterview(session);
        feedback.setRating(request.getRating());
        feedback.setStatus(resolveStatusByRating(request.getRating()));
        feedback.setComment(request.getComment());
        feedback.setIsDeleted(false);

        return toResponse(feedbackRepository.save(feedback));
    }

    @Override
    @Transactional
    public MockInterviewFeedbackResponse update(Long userId, UUID id, UpdateMockInterviewFeedbackRequest request) {
        MockInterviewFeedback feedback = getOwnedFeedback(userId, id);
        feedback.setRating(request.getRating());
        feedback.setStatus(resolveStatusByRating(request.getRating()));
        feedback.setComment(request.getComment());
        return toResponse(feedbackRepository.save(feedback));
    }

    @Override
    @Transactional(readOnly = true)
    public MockInterviewFeedbackResponse getById(Long userId, UUID id) {
        return toResponse(getOwnedFeedback(userId, id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MockInterviewFeedbackResponse> getAll(Long userId) {
        userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found."));
        return feedbackRepository.findByIsDeletedFalseOrderByCreatedAtDesc()
                .stream()
                .filter(item -> item.getUser().getId().equals(userId))
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MockInterviewFeedbackSummaryResponse> getAllFeedback() {
        return feedbackRepository.findByIsDeletedFalseOrderByCreatedAtDesc()
                .stream()
                .map(this::toSummaryResponse)
                .toList();
    }

    @Override
    @Transactional
    public void delete(Long userId, UUID id) {
        MockInterviewFeedback feedback = getOwnedFeedback(userId, id);
        feedback.setIsDeleted(true);
        feedbackRepository.save(feedback);
    }

    private MockInterviewFeedback getOwnedFeedback(Long userId, UUID id) {
        MockInterviewFeedback feedback = feedbackRepository.findByIdAndIsDeletedFalse(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Feedback not found."));
        if (!feedback.getUser().getId().equals(userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not have permission to access this feedback.");
        }
        return feedback;
    }

    private MockInterviewFeedbackStatus resolveStatusByRating(Integer rating) {
        if (rating == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Rating is required.");
        }
        if (rating <= 2) {
            return MockInterviewFeedbackStatus.NEGATIVE;
        }
        if (rating <= 4) {
            return MockInterviewFeedbackStatus.NEUTRAL;
        }
        return MockInterviewFeedbackStatus.POSITIVE;
    }

    private MockInterviewFeedbackResponse toResponse(MockInterviewFeedback feedback) {
        return MockInterviewFeedbackResponse.builder()
                .id(feedback.getId())
                .interviewId(feedback.getInterview().getId())
                .userId(feedback.getUser().getId())
                .rating(feedback.getRating())
                .status(feedback.getStatus())
                .comment(feedback.getComment())
                .isDeleted(feedback.getIsDeleted())
                .createdAt(feedback.getCreatedAt())
                .updatedAt(feedback.getUpdatedAt())
                .build();
    }

    private MockInterviewFeedbackSummaryResponse toSummaryResponse(MockInterviewFeedback feedback) {
        return MockInterviewFeedbackSummaryResponse.builder()
                .id(feedback.getId())
                .fullName(feedback.getUser().getFullName())
                .avatarUrl(feedback.getUser().getAvatarUrl())
                .comment(feedback.getComment())
                .rating(feedback.getRating())
                .createdAt(feedback.getCreatedAt())
                .build();
    }
}
