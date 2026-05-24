package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.MockInterviewStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.repository.MockInterviewSessionRepository;
import com.haunc0716.fithire.service.InterviewSessionService;
import com.haunc0716.fithire.service.mockinterview.model.InterviewFinalReport;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InterviewSessionServiceImpl
        implements InterviewSessionService {

    private static final int DEFAULT_QUESTION_COUNT = 5;
    private static final int MIN_QUESTION_COUNT = 4;
    private static final int MAX_QUESTION_COUNT = 8;
    private static final String DEFAULT_INDUSTRY = "general";
    private static final String DEFAULT_LEVEL = "middle";
    private static final String DEFAULT_INTERVIEW_TYPE = "mixed";

    private final MockInterviewSessionRepository sessionRepository;
    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;

    @Override
    public MockInterviewSession createSession(
            User user,
            StartMockInterviewRequest request
    ) {

        int questionCount =
                resolveQuestionCount(
                        request.getQuestionCount()
                );

        MockInterviewSession session =
                new MockInterviewSession();
        session.setUser(user);
        session.setIndustry(
                DEFAULT_INDUSTRY
        );
        session.setLevel(
                normalizeLabel(
                        request.getLevel(),
                        DEFAULT_LEVEL
                )
        );
        session.setInterviewType(
                normalizeLabel(
                        request.getInterviewType(),
                        DEFAULT_INTERVIEW_TYPE
                )
        );
        session.setJobDescription(
                normalizeRequiredText(
                        request.getJd()
                )
        );
        session.setCvContent(
                null
        );
        session.setTargetQuestionCount(
                questionCount
        );
        session.setAskedQuestionCount(0);
        session.setAnsweredQuestionCount(0);
        session.setRecommendedDurationMinutes(
                resolveRecommendedDuration(
                        questionCount
                )
        );
        session.setStatus(
                MockInterviewStatus.IN_PROGRESS
        );
        session.setAiProvider(
                interviewAiClient.provider()
        );
        session.setAiModel(
                interviewAiClient.model()
        );
        session.setStartedAt(
                LocalDateTime.now()
        );

        return sessionRepository.save(session);
    }

    @Override
    public MockInterviewSession getOwnedSession(
            Long userId,
            UUID sessionId
    ) {

        MockInterviewSession session =
                sessionRepository.findById(sessionId)
                        .orElseThrow(() ->
                                new ApiException(
                                        HttpStatus.NOT_FOUND,
                                        "Mock interview session not found."
                                ));

        if (!session.getUser().getId().equals(userId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to access this interview session."
            );
        }

        return session;
    }

    @Override
    public MockInterviewSession markFailed(
            MockInterviewSession session,
            String errorMessage
    ) {

        session.setStatus(
                MockInterviewStatus.FAILED
        );
        session.setErrorMessage(
                errorMessage
        );
        return sessionRepository.save(session);
    }

    @Override
    public MockInterviewSession completeSession(
            MockInterviewSession session,
            InterviewFinalReport finalReport
    ) {

        session.setStatus(
                MockInterviewStatus.COMPLETED
        );
        session.setCompletedAt(
                LocalDateTime.now()
        );
        session.setOverallScore(
                finalReport.overallScore()
        );
        session.setFinalSummary(
                finalReport.summary()
        );
        session.setStrengthsJson(
                writeAsJson(
                        finalReport.strengths()
                )
        );
        session.setWeaknessesJson(
                writeAsJson(
                        finalReport.weaknesses()
                )
        );
        session.setRecommendationsJson(
                writeAsJson(
                        finalReport.recommendations()
                )
        );

        return sessionRepository.save(session);
    }

    @Override
    public MockInterviewSession cancelSession(
            MockInterviewSession session,
            String reason
    ) {

        session.setStatus(
                MockInterviewStatus.CANCELLED
        );
        session.setCompletedAt(
                LocalDateTime.now()
        );
        session.setErrorMessage(
                normalizeText(reason)
        );

        return sessionRepository.save(session);
    }

    @Override
    public Page<MockInterviewSession> getHistory(
            Long userId,
            Pageable pageable
    ) {

        return sessionRepository
                .findByUserIdOrderByCreatedAtDesc(
                        userId,
                        pageable
                );
    }

    private int resolveQuestionCount(
            Integer questionCount
    ) {

        if (questionCount == null) {
            return DEFAULT_QUESTION_COUNT;
        }

        if (questionCount < MIN_QUESTION_COUNT ||
                questionCount > MAX_QUESTION_COUNT) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "questionCount must be between 4 and 8."
            );
        }

        return questionCount;
    }

    private int resolveRecommendedDuration(
            int questionCount
    ) {

        int duration =
                questionCount * 4;

        if (duration < 15) {
            return 15;
        }

        return Math.min(duration, 30);
    }

    private String normalizeText(
            String value
    ) {

        if (value == null ||
                value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    private String normalizeLabel(
            String value,
            String fallback
    ) {

        String normalized =
                normalizeText(value);

        if (normalized == null) {
            return fallback;
        }

        return normalized;
    }

    private String normalizeRequiredText(
            String value
    ) {

        String normalized =
                normalizeText(value);

        if (normalized == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "jd is required."
            );
        }

        return normalized;
    }

    private String writeAsJson(
            List<String> items
    ) {

        try {
            return objectMapper.writeValueAsString(
                    items == null
                            ? List.of()
                            : items
            );
        } catch (JsonProcessingException ex) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Cannot serialize interview report."
            );
        }
    }
}
