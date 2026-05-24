package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.cvscoring.CvScoringDetailResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringHistoryItemResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringResponse;
import com.haunc0716.fithire.entity.CvScoringDetail;
import com.haunc0716.fithire.entity.CvScoringFeedback;
import com.haunc0716.fithire.entity.CvScoringSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.CvScoringStatus;
import com.haunc0716.fithire.enums.FeedbackType;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.CvScoringDetailRepository;
import com.haunc0716.fithire.repository.CvScoringFeedbackRepository;
import com.haunc0716.fithire.repository.CvScoringSessionRepository;
import com.haunc0716.fithire.service.CvScoringService;
import com.haunc0716.fithire.service.CvTextExtractorService;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.UserService;
import com.haunc0716.fithire.service.cvscoring.AiFeedbackService;
import com.haunc0716.fithire.service.cvscoring.AtsScoringService;
import com.haunc0716.fithire.service.cvscoring.CvParsingService;
import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;
import com.haunc0716.fithire.util.FileValidatorUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CvScoringServiceImpl
        implements CvScoringService {

    private static final int MAX_CV_CHARS = 30000;
    private static final String LIST_SEPARATOR = " || ";

    private final CvTextExtractorService cvTextExtractorService;
    private final CvParsingService cvParsingService;
    private final AtsScoringService atsScoringService;
    private final AiFeedbackService aiFeedbackService;
    private final InterviewAiClient interviewAiClient;

    private final CvScoringSessionRepository sessionRepository;
    private final CvScoringDetailRepository detailRepository;
    private final CvScoringFeedbackRepository feedbackRepository;

    private final UserService userService;

    @Override
    public CvScoringResponse scoreCv(
            Long userId,
            MultipartFile file
    ) {

        FileValidatorUtil.validate(file);

        User user = userService.getActiveUserOrThrow(userId);

        String extractedText = sanitizeForPersistence(
                cvTextExtractorService.extractText(file)
        );

        if (extractedText.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Cannot extract readable text from CV."
            );
        }

        CvScoringSession session = new CvScoringSession();
        session.setUser(user);
        session.setOriginalFileName(
                sanitizeForPersistence(file.getOriginalFilename())
        );
        session.setFileType(
                sanitizeForPersistence(file.getContentType())
        );
        session.setExtractedText(extractedText);
        session.setAiProvider(interviewAiClient.provider());
        session.setAiModel(interviewAiClient.model());
        session.setStatus(CvScoringStatus.PROCESSING);
        sessionRepository.save(session);

        try {
            String scoringText = truncateCvText(extractedText);

            ParsedCvData parsedCvData =
                    cvParsingService.parse(scoringText);

            AtsAnalysisResult atsAnalysisResult =
                    atsScoringService.analyze(parsedCvData, null);

            AiFeedbackResult aiFeedbackResult =
                    aiFeedbackService.generateFeedback(
                            atsAnalysisResult,
                            null,
                            userId,
                            session.getId().toString()
                    );

            session.setOverallScore(atsAnalysisResult.getTotalScore());
            session.setStatus(CvScoringStatus.COMPLETED);
            sessionRepository.save(session);

            List<CvScoringDetailResponse> details =
                    saveDetails(session, atsAnalysisResult);

            saveFeedbacks(session, aiFeedbackResult);

            return buildResponse(
                    session.getId(),
                    atsAnalysisResult,
                    aiFeedbackResult,
                    details
            );

        } catch (Exception exception) {
            session.setStatus(CvScoringStatus.FAILED);
            session.setErrorMessage(
                    sanitizeForPersistence(exception.getMessage())
            );
            sessionRepository.save(session);
            throw exception;
        }
    }

    @Override
    public Page<CvScoringHistoryItemResponse> getHistory(
            Long userId,
            Pageable pageable
    ) {

        userService.getActiveUserOrThrow(userId);

        return sessionRepository
                .findHistoryByUserId(userId, pageable)
                .map(historyItem ->
                        CvScoringHistoryItemResponse.builder()
                                .sessionId(historyItem.getSessionId())
                                .originalFileName(historyItem.getOriginalFileName())
                                .overallScore(historyItem.getOverallScore())
                                .status(historyItem.getStatus() == null ? null : historyItem.getStatus().name())
                                .createdAt(historyItem.getCreatedAt())
                                .build()
                );
    }

    @Override
    public CvScoringResponse getDetail(
            Long userId,
            UUID sessionId
    ) {

        userService.getActiveUserOrThrow(userId);

        var sessionSummary =
                sessionRepository
                        .findSummaryById(sessionId)
                        .orElseThrow(() ->
                                new ApiException(
                                        HttpStatus.NOT_FOUND,
                                        "Session not found"
                                )
                        );

        if (!userId.equals(sessionSummary.getUserId())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to access this session."
            );
        }

        List<CvScoringDetail> persistedDetails =
                detailRepository.findBySessionId(sessionId);

        List<CvScoringDetailResponse> details =
                persistedDetails.stream()
                        .filter(detail -> isCategoryDetail(detail.getCriteriaKey()))
                        .map(detail ->
                                CvScoringDetailResponse.builder()
                                        .criteriaKey(detail.getCriteriaKey())
                                        .criteriaName(detail.getCriteriaName())
                                        .score(detail.getScore())
                                        .feedback(detail.getFeedback())
                                        .suggestion(detail.getSuggestion())
                                        .build()
                        )
                        .toList();

        Integer formatScore = findScoreByKey(persistedDetails, "format");
        Integer sectionScore = findScoreByKey(persistedDetails, "sections");
        Integer keywordScore = findScoreByKey(persistedDetails, "keywords");
        Integer contentScore = findScoreByKey(persistedDetails, "content");

        List<String> missingKeywords =
                parsePersistedList(findFeedbackByKey(persistedDetails, "missing_keywords"));

        List<String> missingSections =
                parsePersistedList(findFeedbackByKey(persistedDetails, "missing_sections"));

        List<String> detectedSkills =
                parsePersistedList(findFeedbackByKey(persistedDetails, "detected_skills"));

        List<CvScoringFeedback> feedbacks =
                feedbackRepository.findBySessionId(sessionId);

        List<String> strengths = extractFeedbacks(feedbacks, FeedbackType.STRENGTH);
        List<String> weaknesses = extractFeedbacks(feedbacks, FeedbackType.WEAKNESS);
        List<String> suggestions = extractFeedbacks(feedbacks, FeedbackType.IMPROVEMENT);

        return CvScoringResponse.builder()
                .sessionId(sessionSummary.getId())
                .totalScore(sessionSummary.getOverallScore())
                .overallScore(sessionSummary.getOverallScore())
                .formatScore(formatScore)
                .sectionScore(sectionScore)
                .keywordScore(keywordScore)
                .contentScore(contentScore)
                .missingKeywords(missingKeywords)
                .missingSections(missingSections)
                .detectedSkills(detectedSkills)
                .details(details)
                .strengths(strengths)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .improvements(suggestions)
                .build();
    }

    private CvScoringResponse buildResponse(
            UUID sessionId,
            AtsAnalysisResult atsAnalysisResult,
            AiFeedbackResult aiFeedbackResult,
            List<CvScoringDetailResponse> details
    ) {

        List<String> strengths = defaultList(aiFeedbackResult.getStrengths());
        List<String> weaknesses = defaultList(aiFeedbackResult.getWeaknesses());
        List<String> suggestions = defaultList(aiFeedbackResult.getSuggestions());

        return CvScoringResponse.builder()
                .sessionId(sessionId)
                .totalScore(atsAnalysisResult.getTotalScore())
                .overallScore(atsAnalysisResult.getTotalScore())
                .formatScore(atsAnalysisResult.getFormatScore())
                .sectionScore(atsAnalysisResult.getSectionScore())
                .keywordScore(atsAnalysisResult.getKeywordScore())
                .contentScore(atsAnalysisResult.getContentScore())
                .missingKeywords(defaultList(atsAnalysisResult.getMissingKeywords()))
                .missingSections(defaultList(atsAnalysisResult.getMissingSections()))
                .detectedSkills(defaultList(atsAnalysisResult.getDetectedSkills()))
                .details(details)
                .strengths(strengths)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .improvements(suggestions)
                .build();
    }

    private List<CvScoringDetailResponse> saveDetails(
            CvScoringSession session,
            AtsAnalysisResult atsAnalysisResult
    ) {

        List<CvScoringDetailResponse> responses = new ArrayList<>();

        responses.add(
                saveCategoryDetail(
                        session,
                        "format",
                        "Format",
                        atsAnalysisResult.getFormatScore(),
                        buildFormatFeedback(atsAnalysisResult.getFormatScore()),
                        "Uu tien bo cuc 1 cot, tieu de ro rang, tranh icon/trang tri qua nhieu."
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "sections",
                        "Sections",
                        atsAnalysisResult.getSectionScore(),
                        buildSectionFeedback(atsAnalysisResult.getMissingSections()),
                        "Dam bao co du cac muc: Skills, Experience, Education, Projects, Summary."
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "keywords",
                        "Keywords",
                        atsAnalysisResult.getKeywordScore(),
                        buildKeywordFeedback(
                                atsAnalysisResult.getKeywordNotes(),
                                atsAnalysisResult.getMissingKeywords()
                        ),
                        "Them keyword dung ngu canh kinh nghiem thuc te, tranh nhoi tu khoa."
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "content",
                        "Content Quality",
                        atsAnalysisResult.getContentScore(),
                        buildContentFeedback(atsAnalysisResult.getContentIssues()),
                        "Viet thanh tuu theo Action + Tech + Impact co so lieu cu the."
                )
        );

        saveListDetail(session, "missing_keywords", "Missing Keywords", atsAnalysisResult.getMissingKeywords());
        saveListDetail(session, "missing_sections", "Missing Sections", atsAnalysisResult.getMissingSections());
        saveListDetail(session, "detected_skills", "Detected Skills", atsAnalysisResult.getDetectedSkills());

        return responses;
    }

    private CvScoringDetailResponse saveCategoryDetail(
            CvScoringSession session,
            String criteriaKey,
            String criteriaName,
            Integer score,
            String feedback,
            String suggestion
    ) {

        CvScoringDetail detail = new CvScoringDetail();
        detail.setSession(session);
        detail.setCriteriaKey(criteriaKey);
        detail.setCriteriaName(criteriaName);
        detail.setScore(score);
        detail.setFeedback(sanitizeForPersistence(feedback));
        detail.setSuggestion(sanitizeForPersistence(suggestion));
        detailRepository.save(detail);

        return CvScoringDetailResponse.builder()
                .criteriaKey(criteriaKey)
                .criteriaName(criteriaName)
                .score(score)
                .feedback(feedback)
                .suggestion(suggestion)
                .build();
    }

    private void saveListDetail(
            CvScoringSession session,
            String criteriaKey,
            String criteriaName,
            List<String> values
    ) {

        CvScoringDetail detail = new CvScoringDetail();
        detail.setSession(session);
        detail.setCriteriaKey(criteriaKey);
        detail.setCriteriaName(criteriaName);
        detail.setScore(null);
        detail.setFeedback(joinForPersistence(values));
        detail.setSuggestion(null);
        detailRepository.save(detail);
    }

    private void saveFeedbacks(
            CvScoringSession session,
            AiFeedbackResult aiFeedbackResult
    ) {

        saveFeedbackList(session, aiFeedbackResult.getStrengths(), FeedbackType.STRENGTH);
        saveFeedbackList(session, aiFeedbackResult.getWeaknesses(), FeedbackType.WEAKNESS);
        saveFeedbackList(session, aiFeedbackResult.getSuggestions(), FeedbackType.IMPROVEMENT);
    }

    private void saveFeedbackList(
            CvScoringSession session,
            List<String> items,
            FeedbackType type
    ) {

        for (String item : defaultList(items)) {
            if (item == null || item.isBlank()) {
                continue;
            }

            CvScoringFeedback feedback = new CvScoringFeedback();
            feedback.setSession(session);
            feedback.setFeedbackType(type);
            feedback.setContent(
                    sanitizeForPersistence(item.trim())
            );
            feedbackRepository.save(feedback);
        }
    }

    private List<String> extractFeedbacks(
            List<CvScoringFeedback> feedbacks,
            FeedbackType type
    ) {

        return defaultList(feedbacks)
                .stream()
                .filter(item -> item.getFeedbackType() == type)
                .map(CvScoringFeedback::getContent)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(line -> !line.isBlank())
                .toList();
    }

    private boolean isCategoryDetail(
            String criteriaKey
    ) {

        return "format".equalsIgnoreCase(criteriaKey) ||
                "sections".equalsIgnoreCase(criteriaKey) ||
                "keywords".equalsIgnoreCase(criteriaKey) ||
                "content".equalsIgnoreCase(criteriaKey);
    }

    private Integer findScoreByKey(
            List<CvScoringDetail> details,
            String key
    ) {

        for (CvScoringDetail detail : defaultList(details)) {
            if (key.equalsIgnoreCase(detail.getCriteriaKey())) {
                return detail.getScore();
            }
        }

        return null;
    }

    private String findFeedbackByKey(
            List<CvScoringDetail> details,
            String key
    ) {

        for (CvScoringDetail detail : defaultList(details)) {
            if (key.equalsIgnoreCase(detail.getCriteriaKey())) {
                return detail.getFeedback();
            }
        }

        return "";
    }

    private List<String> parsePersistedList(
            String rawValue
    ) {

        if (rawValue == null || rawValue.isBlank()) {
            return List.of();
        }

        String[] parts = rawValue.split("\\s*\\|\\|\\s*");
        List<String> values = new ArrayList<>();
        for (String part : parts) {
            String cleaned = part.trim();
            if (!cleaned.isBlank()) {
                values.add(cleaned);
            }
        }

        return values;
    }

    private String joinForPersistence(
            List<String> values
    ) {

        List<String> safeValues = defaultList(values)
                .stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .map(this::sanitizeForPersistence)
                .filter(item -> !item.isBlank())
                .toList();

        if (safeValues.isEmpty()) {
            return "";
        }

        return String.join(LIST_SEPARATOR, safeValues);
    }

    private String sanitizeForPersistence(
            String value
    ) {

        if (value == null || value.isEmpty()) {
            return "";
        }

        String withoutNullBytes =
                value.replace("\u0000", "");

        StringBuilder sanitized =
                new StringBuilder(withoutNullBytes.length());

        for (int index = 0; index < withoutNullBytes.length(); index++) {
            char current = withoutNullBytes.charAt(index);

            if (Character.isHighSurrogate(current)) {
                if (index + 1 < withoutNullBytes.length() &&
                        Character.isLowSurrogate(withoutNullBytes.charAt(index + 1))) {
                    sanitized.append(current);
                    sanitized.append(withoutNullBytes.charAt(index + 1));
                    index++;
                }
                continue;
            }

            if (Character.isLowSurrogate(current)) {
                continue;
            }

            if (!Character.isISOControl(current) ||
                    current == '\n' ||
                    current == '\r' ||
                    current == '\t') {
                sanitized.append(current);
            }
        }

        return sanitized.toString();
    }

    private String buildFormatFeedback(
            int formatScore
    ) {

        if (formatScore >= 18) {
            return "CV co dinh dang kha than thien voi ATS va de parse.";
        }
        if (formatScore >= 14) {
            return "Dinh dang CV tam on, nhung van con khoang trong de toi uu ATS.";
        }
        return "Dinh dang CV chua toi uu cho ATS, can don gian hoa bo cuc va trang tri.";
    }

    private String buildSectionFeedback(
            List<String> missingSections
    ) {

        if (defaultList(missingSections).isEmpty()) {
            return "CV da bao phu day du cac section can thiet cho ATS.";
        }

        return "CV dang thieu section: " + String.join(", ", missingSections) + ".";
    }

    private String buildKeywordFeedback(
            List<String> keywordNotes,
            List<String> missingKeywords
    ) {

        String mode = "Scoring keyword theo ATS technical signals.";

        String notes = String.join(" ", defaultList(keywordNotes));

        if (defaultList(missingKeywords).isEmpty()) {
            return mode + " " + notes;
        }

        return mode + " " + notes + " Missing keywords: " + String.join(", ", missingKeywords) + ".";
    }

    private String buildContentFeedback(
            List<String> contentIssues
    ) {

        if (defaultList(contentIssues).isEmpty()) {
            return "Noi dung CV da the hien tuong doi ro impact va ky nang thuc thi.";
        }

        return String.join(" ", contentIssues.stream().limit(3).toList());
    }

    private String truncateCvText(
            String cvText
    ) {

        if (cvText == null || cvText.length() <= MAX_CV_CHARS) {
            return cvText == null ? "" : cvText;
        }

        return cvText.substring(0, MAX_CV_CHARS);
    }

    private <T> List<T> defaultList(
            List<T> values
    ) {
        return values == null ? List.of() : values;
    }
}
