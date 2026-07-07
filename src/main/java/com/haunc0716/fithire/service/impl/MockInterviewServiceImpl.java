package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.dto.mockinterview.request.MockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.dto.mockinterview.response.*;
import com.haunc0716.fithire.dto.subscription.request.ConsumeUsageRequest;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewFeedback;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.enums.MockInterviewStatus;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.MockInterviewAnswerRepository;
import com.haunc0716.fithire.repository.MockInterviewFeedbackRepository;
import com.haunc0716.fithire.repository.MockInterviewQuestionRepository;
import com.haunc0716.fithire.repository.MockInterviewSessionRepository;
import com.haunc0716.fithire.service.*;
import com.haunc0716.fithire.service.mockinterview.model.GeneratedInterviewQuestion;
import com.haunc0716.fithire.service.mockinterview.model.InterviewAnswerEvaluation;
import com.haunc0716.fithire.service.mockinterview.model.InterviewFinalReport;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MockInterviewServiceImpl
        implements MockInterviewService {

    private static final int MIN_QUESTION_COUNT = 4;
    private static final int MAX_QUESTION_COUNT = 8;

    private final UserService userService;
    private final UsageTrackingService usageTrackingService;
    private final JobDescriptionValidationService jobDescriptionValidationService;
    private final InterviewSessionService interviewSessionService;
    private final QuestionGenerationService questionGenerationService;
    private final AnswerProcessingService answerProcessingService;
    private final InterviewEvaluationService interviewEvaluationService;

    private final MockInterviewSessionRepository sessionRepository;
    private final MockInterviewQuestionRepository questionRepository;
    private final MockInterviewAnswerRepository answerRepository;
    private final MockInterviewFeedbackRepository feedbackRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public StartMockInterviewResponse startSession(
            Long userId,
            StartMockInterviewRequest request
    ) {

        User user =
                userService
                        .getActiveUserOrThrow(
                                userId
                        );

        validateQuestionCount(
                request.getQuestionCount()
        );

        jobDescriptionValidationService
                .validateForMockInterview(
                        userId,
                        request.getJd(),
                        request.getQuestionCount()
                );

        usageTrackingService.consume(
                userId,
                new ConsumeUsageRequest(
                        FeatureCode.MOCK_INTERVIEW,
                        1
                )
        );

        MockInterviewSession session =
                interviewSessionService
                        .createSession(
                                user,
                                request
                        );

        try {
            GeneratedInterviewQuestion generatedQuestion =
                    questionGenerationService
                            .generateNextQuestion(
                                    session,
                                    1,
                                    List.of(),
                                    List.of(),
                                    null
                            );

            MockInterviewQuestion firstQuestion =
                    saveQuestion(
                            session,
                            generatedQuestion,
                            1
                    );

            session.setAskedQuestionCount(1);
            sessionRepository.save(session);

            return StartMockInterviewResponse
                    .builder()
                    .sessionId(
                            session.getId()
                    )
                    .status(
                            session.getStatus()
                    )
                    .targetQuestionCount(
                            session.getTargetQuestionCount()
                    )
                    .recommendedDurationMinutes(
                            session.getRecommendedDurationMinutes()
                    )
                    .nextQuestion(
                            toQuestionResponse(firstQuestion)
                    )
                    .build();
        } catch (Exception ex) {
            interviewSessionService.markFailed(
                    session,
                    ex.getMessage()
            );
            throw ex;
        }
    }

    @Override
    @Transactional
    public SubmitMockInterviewAnswerResponse submitAnswer(
            Long userId,
            UUID sessionId,
            SubmitMockInterviewAnswerRequest request
    ) {

        MockInterviewSession session =
                interviewSessionService
                        .getOwnedSession(
                                userId,
                                sessionId
                        );

        if (session.getStatus() != MockInterviewStatus.IN_PROGRESS) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Interview session is not in progress."
            );
        }

        MockInterviewQuestion question =
                questionRepository.findById(
                                request.getQuestionId()
                        )
                        .orElseThrow(() ->
                                new ApiException(
                                        HttpStatus.NOT_FOUND,
                                        "Question not found."
                                ));

        if (!question.getSession().getId().equals(sessionId)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Question does not belong to this session."
            );
        }

        if (Boolean.TRUE.equals(question.getAnswered())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Question is already answered."
            );
        }

        ProcessedInterviewAnswer processedAnswer =
                answerProcessingService
                        .process(request);

        List<MockInterviewAnswer> previousAnswers =
                answerRepository
                        .findBySessionIdOrderByCreatedAtAsc(
                                sessionId
                        );

        InterviewAnswerEvaluation evaluation =
                interviewEvaluationService
                        .evaluateAnswer(
                                session,
                                question,
                                processedAnswer,
                                previousAnswers
                        );

        MockInterviewAnswer savedAnswer =
                saveAnswer(
                        session,
                        question,
                        processedAnswer,
                        evaluation
                );

        question.setAnswered(true);
        questionRepository.save(question);

        session.setAnsweredQuestionCount(
                session.getAnsweredQuestionCount() + 1
        );

        List<MockInterviewAnswer> answersAfterSubmit =
                new ArrayList<>(previousAnswers);
        answersAfterSubmit.add(savedAnswer);

        if (session.getAnsweredQuestionCount() >=
                session.getTargetQuestionCount()) {

            List<MockInterviewQuestion> allQuestions =
                    questionRepository
                            .findBySessionIdOrderByQuestionOrderAsc(
                                    sessionId
                            );

            InterviewFinalReport finalReport =
                    interviewEvaluationService
                            .buildFinalReport(
                                    session,
                                    allQuestions,
                                    answersAfterSubmit
                            );

            MockInterviewSession completed =
                    interviewSessionService
                            .completeSession(
                                    session,
                                    finalReport
                            );

            return SubmitMockInterviewAnswerResponse
                    .builder()
                    .sessionId(
                            completed.getId()
                    )
                    .status(
                            completed.getStatus()
                    )
                    .answeredQuestionCount(
                            completed.getAnsweredQuestionCount()
                    )
                    .targetQuestionCount(
                            completed.getTargetQuestionCount()
                    )
                    .submittedAnswerText(
                            savedAnswer.getAnswerText()
                    )
                    .evaluation(
                            toEvaluationResponse(evaluation)
                    )
                    .finalReport(
                            toFinalReportResponse(finalReport)
                    )
                    .build();
        }

        List<MockInterviewQuestion> askedQuestions =
                questionRepository
                        .findBySessionIdOrderByQuestionOrderAsc(
                                sessionId
                        );

        int nextOrder =
                session.getAskedQuestionCount() + 1;

        GeneratedInterviewQuestion generatedNextQuestion =
                questionGenerationService
                        .generateNextQuestion(
                                session,
                                nextOrder,
                                askedQuestions,
                                answersAfterSubmit,
                                evaluation.followUpQuestion()
                        );

        MockInterviewQuestion nextQuestion =
                saveQuestion(
                        session,
                        generatedNextQuestion,
                        nextOrder
                );

        session.setAskedQuestionCount(nextOrder);
        sessionRepository.save(session);

        return SubmitMockInterviewAnswerResponse
                .builder()
                .sessionId(
                        session.getId()
                )
                .status(
                        session.getStatus()
                )
                .answeredQuestionCount(
                        session.getAnsweredQuestionCount()
                )
                .targetQuestionCount(
                        session.getTargetQuestionCount()
                )
                .submittedAnswerText(
                        savedAnswer.getAnswerText()
                )
                .evaluation(
                        toEvaluationResponse(evaluation)
                )
                .nextQuestion(
                        toQuestionResponse(nextQuestion)
                )
                .build();
    }

    @Override
    @Transactional
    public CompleteMockInterviewResponse completeSession(
            Long userId,
            UUID sessionId
    ) {

        MockInterviewSession session =
                interviewSessionService
                        .getOwnedSession(
                                userId,
                                sessionId
                        );

        if (session.getStatus() == MockInterviewStatus.COMPLETED) {
            return CompleteMockInterviewResponse
                    .builder()
                    .sessionId(
                            session.getId()
                    )
                    .status(
                            session.getStatus()
                    )
                    .answeredQuestionCount(
                            session.getAnsweredQuestionCount()
                    )
                    .targetQuestionCount(
                            session.getTargetQuestionCount()
                    )
                    .finalReport(
                            buildStoredFinalReport(session)
                    )
                    .build();
        }

        List<MockInterviewQuestion> questions =
                questionRepository
                        .findBySessionIdOrderByQuestionOrderAsc(
                                sessionId
                        );

        List<MockInterviewAnswer> answers =
                answerRepository
                        .findBySessionIdOrderByCreatedAtAsc(
                                sessionId
                        );

        if (answers.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot complete interview without answers."
            );
        }

        InterviewFinalReport finalReport =
                interviewEvaluationService
                        .buildFinalReport(
                                session,
                                questions,
                                answers
                        );

        MockInterviewSession completed =
                interviewSessionService
                        .completeSession(
                                session,
                                finalReport
                        );

        return CompleteMockInterviewResponse
                .builder()
                .sessionId(
                        completed.getId()
                )
                .status(
                        completed.getStatus()
                )
                .answeredQuestionCount(
                        completed.getAnsweredQuestionCount()
                )
                .targetQuestionCount(
                        completed.getTargetQuestionCount()
                )
                .finalReport(
                        toFinalReportResponse(finalReport)
                )
                .build();
    }

    @Override
    @Transactional
    public CancelMockInterviewResponse cancelSession(
            Long userId,
            UUID sessionId
    ) {

        MockInterviewSession session =
                interviewSessionService
                        .getOwnedSession(
                                userId,
                                sessionId
                        );

        if (session.getStatus() != MockInterviewStatus.IN_PROGRESS) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Only in-progress sessions can be cancelled."
            );
        }

        MockInterviewSession cancelled =
                interviewSessionService
                        .cancelSession(
                                session,
                                "Cancelled by user."
                        );

        return CancelMockInterviewResponse
                .builder()
                .sessionId(
                        cancelled.getId()
                )
                .status(
                        cancelled.getStatus()
                )
                .answeredQuestionCount(
                        cancelled.getAnsweredQuestionCount()
                )
                .targetQuestionCount(
                        cancelled.getTargetQuestionCount()
                )
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<MockInterviewHistoryItemResponse> getHistory(
            Long userId,
            Pageable pageable
    ) {

        userService
                .getActiveUserOrThrow(
                        userId
                );

        return interviewSessionService
                .getHistory(
                        userId,
                        pageable
                )
                .map(session ->
                        MockInterviewHistoryItemResponse
                                .builder()
                                .sessionId(
                                        session.getId()
                                )
                                .level(
                                        session.getLevel()
                                )
                                .interviewType(
                                        session.getInterviewType()
                                )
                                .status(
                                        session.getStatus()
                                )
                                .overallScore(
                                        session.getOverallScore()
                                )
                                .answeredQuestionCount(
                                        session.getAnsweredQuestionCount()
                                )
                                .targetQuestionCount(
                                        session.getTargetQuestionCount()
                                )
                                .createdAt(
                                        session.getCreatedAt()
                                )
                                .completedAt(
                                        session.getCompletedAt()
                                )
                                .build()
                );
    }

    @Override
    @Transactional(readOnly = true)
    public MockInterviewSessionDetailResponse getDetail(
            Long userId,
            UUID sessionId
    ) {

        MockInterviewSession session =
                interviewSessionService
                        .getOwnedSession(
                                userId,
                                sessionId
                        );

        List<MockInterviewQuestion> questions =
                questionRepository
                        .findBySessionIdOrderByQuestionOrderAsc(
                                sessionId
                        );

        List<MockInterviewAnswer> answers =
                answerRepository
                        .findBySessionIdOrderByCreatedAtAsc(
                                sessionId
                        );

        Map<UUID, MockInterviewAnswer> answerByQuestionId =
                answers.stream()
                        .collect(Collectors.toMap(
                                answer -> answer.getQuestion().getId(),
                                Function.identity(),
                                (left, right) -> right
                        ));

        List<MockInterviewDetailQaResponse> qaItems =
                questions.stream()
                        .map(question -> {
                            MockInterviewAnswer answer =
                                    answerByQuestionId.get(
                                            question.getId()
                                    );

                            return MockInterviewDetailQaResponse
                                    .builder()
                                    .questionId(
                                            question.getId()
                                    )
                                    .questionOrder(
                                            question.getQuestionOrder()
                                    )
                                    .questionText(
                                            question.getQuestionText()
                                    )
                                    .category(
                                            question.getCategory()
                                    )
                                    .answerText(
                                            answer == null ? null : answer.getAnswerText()
                                    )
                                    .inputType(
                                            answer == null ? null : answer.getInputType()
                                    )
                                    .contentScore(
                                            answer == null ? null : answer.getContentScore()
                                    )
                                    .communicationScore(
                                            answer == null ? null : answer.getCommunicationScore()
                                    )
                                    .technicalScore(
                                            answer == null ? null : answer.getTechnicalScore()
                                    )
                                    .overallScore(
                                            answer == null ? null : answer.getOverallScore()
                                    )
                                    .feedback(
                                            answer == null ? null : answer.getFeedback()
                                    )
                                    .followUpQuestion(
                                            answer == null ? null : answer.getFollowUpQuestion()
                                    )
                                    .audioUrl(
                                            answer == null ? null : answer.getAudioUrl()
                                    )
                                    .audioDurationMs(
                                            answer == null ? null : answer.getAudioDurationMs()
                                    )
                                    .audioMimeType(
                                            answer == null ? null : answer.getAudioMimeType()
                                    )
                                    .build();
                        })
                        .toList();

        return MockInterviewSessionDetailResponse
                .builder()
                .sessionId(
                        session.getId()
                )
                .level(
                        session.getLevel()
                )
                .interviewType(
                        session.getInterviewType()
                )
                .jd(
                        session.getJobDescription()
                )
                .status(
                        session.getStatus()
                )
                .targetQuestionCount(
                        session.getTargetQuestionCount()
                )
                .askedQuestionCount(
                        session.getAskedQuestionCount()
                )
                .answeredQuestionCount(
                        session.getAnsweredQuestionCount()
                )
                .recommendedDurationMinutes(
                        session.getRecommendedDurationMinutes()
                )
                .startedAt(
                        session.getStartedAt()
                )
                .completedAt(
                        session.getCompletedAt()
                )
                .qaItems(
                        qaItems
                )
                .finalReport(
                        buildStoredFinalReport(session)
                )
                .build();
    }

    @Override
    @Transactional
    public MockInterviewFeedbackResponse submitFeedback(
            Long userId,
            UUID sessionId,
            MockInterviewFeedbackRequest request
    ) {

        MockInterviewSession session =
                interviewSessionService
                        .getOwnedSession(
                                userId,
                                sessionId
                        );

        if (session.getStatus() != MockInterviewStatus.COMPLETED) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Feedback can only be submitted after the interview is completed."
            );
        }

        MockInterviewFeedback feedback =
                feedbackRepository
                        .findBySessionIdAndSessionUserId(
                                sessionId,
                                userId
                        )
                        .orElseGet(MockInterviewFeedback::new);

        feedback.setSession(session);
        feedback.setOverallRating(request.overallRating());
        feedback.setRealismRating(request.realismRating());
        feedback.setQuestionQualityRating(request.questionQualityRating());
        feedback.setAiFeedbackRating(request.aiFeedbackRating());
        feedback.setLikedMost(trimToNull(request.likedMost()));
        feedback.setImprovementSuggestion(trimToNull(request.improvementSuggestion()));
        feedback.setAdditionalComment(trimToNull(request.additionalComment()));

        return toFeedbackResponse(feedbackRepository.save(feedback));
    }

    private MockInterviewQuestion saveQuestion(
            MockInterviewSession session,
            GeneratedInterviewQuestion generatedQuestion,
            int order
    ) {

        MockInterviewQuestion question =
                new MockInterviewQuestion();
        question.setSession(session);
        question.setQuestionOrder(order);
        question.setQuestionText(
                generatedQuestion.questionText()
        );
        question.setCategory(
                generatedQuestion.category()
        );
        question.setSource(
                generatedQuestion.source()
        );
        question.setAnswered(false);
        question.setAskedAt(
                LocalDateTime.now()
        );
        return questionRepository.save(question);
    }

    private MockInterviewAnswer saveAnswer(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer,
            InterviewAnswerEvaluation evaluation
    ) {

        MockInterviewAnswer answer =
                new MockInterviewAnswer();
        answer.setSession(session);
        answer.setQuestion(question);
        answer.setInputType(
                processedAnswer.inputType()
        );
        answer.setAnswerText(
                processedAnswer.answerText()
        );
        answer.setAnswerWordCount(
                processedAnswer.wordCount()
        );
        answer.setSpeechRateWpm(
                processedAnswer.speechRateWpm()
        );
        answer.setFillerWordCount(
                processedAnswer.fillerWordCount()
        );
        answer.setVocalToneScore(
                processedAnswer.vocalToneScore()
        );
        answer.setIntonationScore(
                processedAnswer.intonationScore()
        );
        answer.setAudioStorageKey(
                processedAnswer.audioStorageKey()
        );
        answer.setAudioUrl(
                processedAnswer.audioUrl()
        );
        answer.setAudioMimeType(
                processedAnswer.audioMimeType()
        );
        answer.setAudioOriginalFileName(
                processedAnswer.audioOriginalFileName()
        );
        answer.setAudioSizeBytes(
                processedAnswer.audioSizeBytes()
        );
        answer.setAudioDurationMs(
                processedAnswer.audioDurationMs()
        );
        answer.setTranscriptConfidence(
                processedAnswer.transcriptConfidence()
        );
        answer.setSttProvider(
                processedAnswer.sttProvider()
        );
        answer.setSttModel(
                processedAnswer.sttModel()
        );
        answer.setContentScore(
                evaluation.contentScore()
        );
        answer.setCommunicationScore(
                evaluation.communicationScore()
        );
        answer.setTechnicalScore(
                evaluation.technicalScore()
        );
        answer.setOverallScore(
                evaluation.overallScore()
        );
        answer.setFeedback(
                evaluation.feedback()
        );
        answer.setFollowUpQuestion(
                evaluation.followUpQuestion()
        );

        MockInterviewAnswer saved =
                answerRepository.save(answer);

        if (saved.getAudioStorageKey() != null &&
                !saved.getAudioStorageKey().isBlank() &&
                (saved.getAudioUrl() == null || saved.getAudioUrl().isBlank())) {
            saved.setAudioUrl(
                    "/api/mock-interview/answers/" + saved.getId() + "/audio"
            );
            saved = answerRepository.save(saved);
        }

        return saved;
    }

    private MockInterviewQuestionResponse toQuestionResponse(
            MockInterviewQuestion question
    ) {

        return MockInterviewQuestionResponse
                .builder()
                .questionId(
                        question.getId()
                )
                .questionOrder(
                        question.getQuestionOrder()
                )
                .questionText(
                        question.getQuestionText()
                )
                .category(
                        question.getCategory()
                )
                .source(
                        question.getSource()
                )
                .build();
    }

    private MockInterviewAnswerEvaluationResponse toEvaluationResponse(
            InterviewAnswerEvaluation evaluation
    ) {

        return MockInterviewAnswerEvaluationResponse
                .builder()
                .contentScore(
                        evaluation.contentScore()
                )
                .communicationScore(
                        evaluation.communicationScore()
                )
                .technicalScore(
                        evaluation.technicalScore()
                )
                .overallScore(
                        evaluation.overallScore()
                )
                .feedback(
                        evaluation.feedback()
                )
                .followUpQuestion(
                        evaluation.followUpQuestion()
                )
                .build();
    }

    private MockInterviewFinalReportResponse toFinalReportResponse(
            InterviewFinalReport finalReport
    ) {

        return MockInterviewFinalReportResponse
                .builder()
                .overallScore(
                        finalReport.overallScore()
                )
                .summary(
                        finalReport.summary()
                )
                .strengths(
                        finalReport.strengths()
                )
                .weaknesses(
                        finalReport.weaknesses()
                )
                .recommendations(
                        finalReport.recommendations()
                )
                .build();
    }

    private MockInterviewFinalReportResponse buildStoredFinalReport(
            MockInterviewSession session
    ) {

        if (session.getFinalSummary() == null ||
                session.getFinalSummary().isBlank()) {
            return null;
        }

        return MockInterviewFinalReportResponse
                .builder()
                .overallScore(
                        session.getOverallScore()
                )
                .summary(
                        session.getFinalSummary()
                )
                .strengths(
                        parseStringList(session.getStrengthsJson())
                )
                .weaknesses(
                        parseStringList(session.getWeaknessesJson())
                )
                .recommendations(
                        parseStringList(session.getRecommendationsJson())
                )
                .build();
    }

    private MockInterviewFeedbackResponse toFeedbackResponse(
            MockInterviewFeedback feedback
    ) {

        return MockInterviewFeedbackResponse
                .builder()
                .feedbackId(
                        feedback.getId()
                )
                .sessionId(
                        feedback.getSession().getId()
                )
                .overallRating(
                        feedback.getOverallRating()
                )
                .realismRating(
                        feedback.getRealismRating()
                )
                .questionQualityRating(
                        feedback.getQuestionQualityRating()
                )
                .aiFeedbackRating(
                        feedback.getAiFeedbackRating()
                )
                .likedMost(
                        feedback.getLikedMost()
                )
                .improvementSuggestion(
                        feedback.getImprovementSuggestion()
                )
                .additionalComment(
                        feedback.getAdditionalComment()
                )
                .createdAt(
                        feedback.getCreatedAt()
                )
                .updatedAt(
                        feedback.getUpdatedAt()
                )
                .build();
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private void validateQuestionCount(
            Integer questionCount
    ) {

        if (questionCount == null) {
            return;
        }

        if (questionCount < MIN_QUESTION_COUNT ||
                questionCount > MAX_QUESTION_COUNT) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "questionCount must be between 4 and 8."
            );
        }
    }

    private List<String> parseStringList(
            String json
    ) {

        if (json == null || json.isBlank()) {
            return List.of();
        }

        try {
            return objectMapper.readValue(
                    json,
                    new TypeReference<List<String>>() {
                    }
            );
        } catch (Exception ex) {
            return List.of();
        }
    }
}
