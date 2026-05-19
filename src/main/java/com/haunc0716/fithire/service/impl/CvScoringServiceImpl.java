package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.dto.cvscoring.*;
import com.haunc0716.fithire.entity.*;
import com.haunc0716.fithire.enums.*;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.*;
import com.haunc0716.fithire.service.*;
import com.haunc0716.fithire.util.FileValidatorUtil;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CvScoringServiceImpl
        implements CvScoringService {

    private static final int MAX_CV_CHARS = 20000;

    private final CvTextExtractorService
            cvTextExtractorService;

    private final CvAiClient
            cvAiClient;

    private final CvScoringSessionRepository
            sessionRepository;

    private final CvScoringDetailRepository
            detailRepository;

    private final CvScoringFeedbackRepository
            feedbackRepository;

    private final ObjectMapper
            objectMapper;

    private final UserService
            userService;

    @Override
    @SneakyThrows
    public CvScoringResponse scoreCv(
            Long userId,
            MultipartFile file
    ) {

        FileValidatorUtil.validate(file);

        User user =
                userService
                        .getActiveUserOrThrow(
                                userId
                        );

        // 1. Extract CV text

        String extractedText =
                cvTextExtractorService
                        .extractText(file);

        // 2. Create session

        CvScoringSession session =
                new CvScoringSession();

        session.setUser(user);

        session.setOriginalFileName(
                file.getOriginalFilename()
        );

        session.setFileType(
                file.getContentType()
        );

        session.setExtractedText(
                extractedText
        );

        session.setAiProvider(
                cvAiClient.provider()
        );

        session.setAiModel(
                cvAiClient.model()
        );

        session.setStatus(
                CvScoringStatus.PROCESSING
        );

        sessionRepository.save(session);

        try {

            // 3. Call AI

            String scoringPrompt =
                    buildScoringPrompt(
                            truncateCvText(extractedText)
                    );
            String cleanJson =
                    cvAiClient.generateJson(
                            scoringPrompt,
                            AiUseCase.CV_SCORING,
                            userId,
                            session.getId().toString()
                    );

            CvScoringAiResult aiResult =
                    objectMapper.readValue(
                            cleanJson,
                            CvScoringAiResult.class
                    );

            // 7. Update session

            session.setOverallScore(
                    aiResult.getOverallScore()
            );

            session.setStatus(
                    CvScoringStatus.COMPLETED
            );

            sessionRepository.save(session);

            // 8. Save details

            List<CvScoringDetailResponse>
                    detailResponses =
                    saveDetails(
                            session,
                            aiResult
                    );

            // 9. Save feedbacks

            saveFeedbacks(
                    session,
                    aiResult
            );

            // 10. Return response

            return CvScoringResponse
                    .builder()
                    .sessionId(
                            session.getId()
                    )
                    .overallScore(
                            aiResult.getOverallScore()
                    )
                    .details(
                            detailResponses
                    )
                    .strengths(
                            aiResult.getStrengths()
                    )
                    .weaknesses(
                            aiResult.getWeaknesses()
                    )
                    .improvements(
                            aiResult.getImprovements()
                    )
                    .build();

        } catch (Exception e) {

            session.setStatus(
                    CvScoringStatus.FAILED
            );

            session.setErrorMessage(
                    e.getMessage()
            );

            sessionRepository.save(session);

            throw e;
        }
    }

    private String truncateCvText(
            String cvText
    ) {

        if (cvText == null ||
                cvText.length() <= MAX_CV_CHARS) {
            return cvText == null ? "" : cvText;
        }

        return cvText.substring(
                0,
                MAX_CV_CHARS
        );
    }

    private String buildScoringPrompt(
            String cvText
    ) {

        return """
                You are an expert ATS evaluator and HR recruiter.

                Evaluate this CV carefully.

                Score each category from 0 to 100.

                Return ONLY valid JSON.

                {
                  "overallScore": 0,
                  "details": [
                    {
                      "criteriaKey": "",
                      "criteriaName": "",
                      "score": 0,
                      "feedback": "",
                      "suggestion": ""
                    }
                  ],
                  "strengths": [],
                  "weaknesses": [],
                  "improvements": []
                }

                CV CONTENT:
                """ + cvText;
    }

    @Override
    public Page<CvScoringHistoryItemResponse>
    getHistory(
            Long userId,
            Pageable pageable
    ) {

        userService
                .getActiveUserOrThrow(
                        userId
                );

        return sessionRepository
                .findByUserIdOrderByCreatedAtDesc(
                        userId,
                        pageable
                )
                .map(session ->
                        CvScoringHistoryItemResponse
                                .builder()
                                .sessionId(
                                        session.getId()
                                )
                                .originalFileName(
                                        session.getOriginalFileName()
                                )
                                .overallScore(
                                        session.getOverallScore()
                                )
                                .status(
                                        session.getStatus()
                                                .name()
                                )
                                .createdAt(
                                        session.getCreatedAt()
                                )
                                .build()
                );
    }

    @Override
    public CvScoringResponse getDetail(
            Long userId,
            UUID sessionId
    ) {

        userService
                .getActiveUserOrThrow(
                        userId
                );

        CvScoringSession session =
                sessionRepository
                        .findById(sessionId)
                        .orElseThrow(
                                () ->
                                        new ApiException(
                                                HttpStatus.NOT_FOUND,
                                                "Session not found"
                                        )
                        );

        if (!session.getUser().getId().equals(userId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to access this session."
            );
        }

        List<CvScoringDetailResponse>
                details =
                detailRepository
                        .findBySessionId(sessionId)
                        .stream()
                        .map(detail ->
                                CvScoringDetailResponse
                                        .builder()
                                        .criteriaKey(
                                                detail.getCriteriaKey()
                                        )
                                        .criteriaName(
                                                detail.getCriteriaName()
                                        )
                                        .score(
                                                detail.getScore()
                                        )
                                        .feedback(
                                                detail.getFeedback()
                                        )
                                        .suggestion(
                                                detail.getSuggestion()
                                        )
                                        .build()
                        )
                        .toList();

        List<CvScoringFeedback>
                feedbacks =
                feedbackRepository
                        .findBySessionId(sessionId);

        return CvScoringResponse
                .builder()
                .sessionId(
                        session.getId()
                )
                .overallScore(
                        session.getOverallScore()
                )
                .details(details)
                .strengths(
                        extractFeedbacks(
                                feedbacks,
                                FeedbackType.STRENGTH
                        )
                )
                .weaknesses(
                        extractFeedbacks(
                                feedbacks,
                                FeedbackType.WEAKNESS
                        )
                )
                .improvements(
                        extractFeedbacks(
                                feedbacks,
                                FeedbackType.IMPROVEMENT
                        )
                )
                .build();
    }

    private List<CvScoringDetailResponse>
    saveDetails(
            CvScoringSession session,
            CvScoringAiResult aiResult
    ) {

        List<CvScoringDetailResponse>
                responses =
                new ArrayList<>();

        if (aiResult.getDetails() == null) {
            return responses;
        }

        for (CvScoringAiDetail aiDetail
                : aiResult.getDetails()) {

            CvScoringDetail detail =
                    new CvScoringDetail();

            detail.setSession(session);

            detail.setCriteriaKey(
                    aiDetail.getCriteriaKey()
            );

            detail.setCriteriaName(
                    aiDetail.getCriteriaName()
            );

            detail.setScore(
                    aiDetail.getScore()
            );

            detail.setFeedback(
                    aiDetail.getFeedback()
            );

            detail.setSuggestion(
                    aiDetail.getSuggestion()
            );

            detailRepository.save(detail);

            responses.add(
                    CvScoringDetailResponse
                            .builder()
                            .criteriaKey(
                                    detail.getCriteriaKey()
                            )
                            .criteriaName(
                                    detail.getCriteriaName()
                            )
                            .score(
                                    detail.getScore()
                            )
                            .feedback(
                                    detail.getFeedback()
                            )
                            .suggestion(
                                    detail.getSuggestion()
                            )
                            .build()
            );
        }

        return responses;
    }

    private void saveFeedbacks(
            CvScoringSession session,
            CvScoringAiResult aiResult
    ) {

        saveFeedbackList(
                session,
                aiResult.getStrengths(),
                FeedbackType.STRENGTH
        );

        saveFeedbackList(
                session,
                aiResult.getWeaknesses(),
                FeedbackType.WEAKNESS
        );

        saveFeedbackList(
                session,
                aiResult.getImprovements(),
                FeedbackType.IMPROVEMENT
        );
    }

    private void saveFeedbackList(
            CvScoringSession session,
            List<String> items,
            FeedbackType type
    ) {

        if (items == null) {
            return;
        }

        for (String item : items) {

            CvScoringFeedback feedback =
                    new CvScoringFeedback();

            feedback.setSession(session);

            feedback.setFeedbackType(type);

            feedback.setContent(item);

            feedbackRepository.save(feedback);
        }
    }

    private List<String> extractFeedbacks(
            List<CvScoringFeedback> feedbacks,
            FeedbackType type
    ) {

        return feedbacks
                .stream()
                .filter(f ->
                        f.getFeedbackType()
                                == type
                )
                .map(
                        CvScoringFeedback::getContent
                )
                .toList();
    }
}
