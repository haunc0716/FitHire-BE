package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.admin.response.AdminMockInterviewFeedbackResponse;
import com.haunc0716.fithire.entity.MockInterviewFeedback;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.repository.MockInterviewFeedbackRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminMockInterviewFeedbackService {

    private final MockInterviewFeedbackRepository feedbackRepository;

    @Transactional(readOnly = true)
    public List<AdminMockInterviewFeedbackResponse> getLatestFeedbacks() {
        return feedbackRepository.findTop100ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private AdminMockInterviewFeedbackResponse toResponse(MockInterviewFeedback feedback) {
        MockInterviewSession session = feedback.getSession();
        User user = session.getUser();

        return new AdminMockInterviewFeedbackResponse(
                feedback.getId(),
                session.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                session.getInterviewType(),
                session.getLevel(),
                session.getOverallScore(),
                feedback.getOverallRating(),
                feedback.getRealismRating(),
                feedback.getQuestionQualityRating(),
                feedback.getAiFeedbackRating(),
                feedback.getLikedMost(),
                feedback.getImprovementSuggestion(),
                feedback.getAdditionalComment(),
                session.getCompletedAt(),
                feedback.getCreatedAt(),
                feedback.getUpdatedAt()
        );
    }
}
