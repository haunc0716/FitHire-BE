package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.cvscoring.CvScoringDetailResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringHistoryItemResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringResponse;
import com.haunc0716.fithire.dto.subscription.request.ConsumeUsageRequest;
import com.haunc0716.fithire.entity.CvScoringDetail;
import com.haunc0716.fithire.entity.CvScoringFeedback;
import com.haunc0716.fithire.entity.CvScoringSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.FeatureCode;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.enums.CvScoringStatus;
import com.haunc0716.fithire.enums.FeedbackType;
import com.haunc0716.fithire.repository.CvScoringDetailRepository;
import com.haunc0716.fithire.repository.CvScoringFeedbackRepository;
import com.haunc0716.fithire.repository.CvScoringSessionRepository;
import com.haunc0716.fithire.service.CvScoringService;
import com.haunc0716.fithire.service.CvTextExtractorService;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.UsageTrackingService;
import com.haunc0716.fithire.service.UserService;
import com.haunc0716.fithire.service.cvscoring.AiFeedbackService;
import com.haunc0716.fithire.service.cvscoring.AtsScoringService;
import com.haunc0716.fithire.service.cvscoring.CvDomainDetectionService;
import com.haunc0716.fithire.service.cvscoring.CvDomainProfileService;
import com.haunc0716.fithire.service.cvscoring.CvParsingService;
import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainDetectionResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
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
import java.util.Locale;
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
    private final CvDomainDetectionService cvDomainDetectionService;
    private final CvDomainProfileService cvDomainProfileService;
    private final AtsScoringService atsScoringService;
    private final AiFeedbackService aiFeedbackService;
    private final InterviewAiClient interviewAiClient;

    private final CvScoringSessionRepository sessionRepository;
    private final CvScoringDetailRepository detailRepository;
    private final CvScoringFeedbackRepository feedbackRepository;

    private final UserService userService;
    private final UsageTrackingService usageTrackingService;

    @Override
    @jakarta.transaction.Transactional
    public CvScoringResponse scoreCv(
            Long userId,
            MultipartFile file
    ) {

        FileValidatorUtil.validate(file);

        User user = userService.getActiveUserOrThrow(userId);

        usageTrackingService.consume(userId, new ConsumeUsageRequest(FeatureCode.CV_SCORING, 1));

        String extractedText = sanitizeForPersistence(
                cvTextExtractorService.extractText(file)
        );

        if (extractedText.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Không thể trích xuất nội dung đọc được từ CV."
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

            CvDomainDetectionResult domainDetectionResult =
                    cvDomainDetectionService.detect(
                            scoringText,
                            userId,
                            session.getId().toString()
                    );

            CvDomainProfile domainProfile =
                    cvDomainProfileService.getProfile(
                            domainDetectionResult.getDomain()
                    );

            AtsAnalysisResult atsAnalysisResult =
                    atsScoringService.analyze(
                            parsedCvData,
                            null,
                            domainProfile
                    );

            AiFeedbackResult aiFeedbackResult =
                    aiFeedbackService.generateFeedback(
                            atsAnalysisResult,
                            null,
                            domainProfile,
                            userId,
                            session.getId().toString()
                    );

            session.setOverallScore(atsAnalysisResult.getTotalScore());
            session.setDetectedDomain(domainProfile.getDomain().code());
            session.setDomainConfidence(domainDetectionResult.getConfidence());
            session.setAppliedRubric(domainProfile.getRubricCode());
            session.setStatus(CvScoringStatus.COMPLETED);
            sessionRepository.save(session);

            List<CvScoringDetailResponse> details =
                    saveDetails(session, atsAnalysisResult, domainProfile);

            saveFeedbacks(session, aiFeedbackResult);

            return buildResponse(
                    session.getId(),
                    atsAnalysisResult,
                    aiFeedbackResult,
                    details,
                    domainProfile,
                    domainDetectionResult.getConfidence()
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
                                .detectedDomain(historyItem.getDetectedDomain())
                                .domainConfidence(historyItem.getDomainConfidence())
                                .appliedRubric(historyItem.getAppliedRubric())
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
                                        "Không tìm thấy phiên chấm điểm."
                                )
                        );

        if (!userId.equals(sessionSummary.getUserId())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Bạn không có quyền truy cập phiên này."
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
                .detectedDomain(sessionSummary.getDetectedDomain())
                .domainConfidence(sessionSummary.getDomainConfidence())
                .appliedRubric(sessionSummary.getAppliedRubric())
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
            List<CvScoringDetailResponse> details,
            CvDomainProfile domainProfile,
            Double domainConfidence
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
                .detectedDomain(domainProfile.getDomain().code())
                .domainConfidence(domainConfidence)
                .appliedRubric(domainProfile.getRubricCode())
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
            AtsAnalysisResult atsAnalysisResult,
            CvDomainProfile domainProfile
    ) {

        List<CvScoringDetailResponse> responses = new ArrayList<>();

        responses.add(
                saveCategoryDetail(
                        session,
                        "format",
                        "Định dạng",
                        atsAnalysisResult.getFormatScore(),
                        buildFormatFeedback(atsAnalysisResult.getFormatScore()),
                        "Ưu tiên bố cục một cột, tiêu đề rõ ràng, hạn chế icon và trang trí rườm rà."
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "sections",
                        "Cấu trúc mục",
                        atsAnalysisResult.getSectionScore(),
                        buildSectionFeedback(atsAnalysisResult.getMissingSections()),
                        "Đảm bảo có đủ các mục: Kỹ năng, Kinh nghiệm, Học vấn, Dự án, Tóm tắt nghề nghiệp."
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "keywords",
                        "Từ khóa",
                        atsAnalysisResult.getKeywordScore(),
                        buildKeywordFeedback(
                                atsAnalysisResult.getKeywordNotes(),
                                atsAnalysisResult.getMissingKeywords(),
                                domainProfile
                        ),
                        "Bổ sung từ khóa đúng ngữ cảnh kinh nghiệm thực tế theo domain " + domainProfile.getDomain().label().toLowerCase(Locale.ROOT) + "."
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "content",
                        "Chất lượng nội dung",
                        atsAnalysisResult.getContentScore(),
                        buildContentFeedback(atsAnalysisResult.getContentIssues(), domainProfile),
                        buildContentSuggestion(domainProfile)
                )
        );

        saveListDetail(session, "missing_keywords", "Từ khóa thiếu", atsAnalysisResult.getMissingKeywords());
        saveListDetail(session, "missing_sections", "Mục còn thiếu", atsAnalysisResult.getMissingSections());
        saveListDetail(session, "detected_skills", "Kỹ năng phát hiện", atsAnalysisResult.getDetectedSkills());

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

        if (formatScore >= 16) {
            return "CV có định dạng tốt và thân thiện với ATS.";
        }
        if (formatScore >= 10) {
            return "Định dạng CV tạm ổn, vẫn còn dư địa để tối ưu.";
        }
        return "Định dạng CV chưa tối ưu cho ATS, cần đơn giản hóa bố cục.";
    }

    private String buildSectionFeedback(
            List<String> missingSections
    ) {

        if (defaultList(missingSections).isEmpty()) {
            return "CV đã bao phủ đầy đủ các mục quan trọng.";
        }

        return "CV đang thiếu các mục: " + String.join(", ", missingSections) + ".";
    }

    private String buildKeywordFeedback(
            List<String> keywordNotes,
            List<String> missingKeywords,
            CvDomainProfile domainProfile
    ) {

        String mode = "Chấm từ khóa theo rubric " + domainProfile.getRubricName() + ".";
        String notes = String.join(" ", defaultList(keywordNotes));

        if (defaultList(missingKeywords).isEmpty()) {
            return mode + " " + notes;
        }

        return mode + " " + notes + " Từ khóa còn thiếu: " + String.join(", ", missingKeywords) + ".";
    }

    private String buildContentFeedback(
            List<String> contentIssues,
            CvDomainProfile domainProfile
    ) {

        if (defaultList(contentIssues).isEmpty()) {
            return "Nội dung CV đã thể hiện khá rõ tác động công việc theo domain " + domainProfile.getDomain().label().toLowerCase(Locale.ROOT) + ".";
        }

        return String.join(" ", contentIssues.stream().limit(3).toList());
    }

    private String buildContentSuggestion(
            CvDomainProfile domainProfile
    ) {
        return switch (domainProfile.getDomain()) {
            case TECH -> "Viết thành tựu theo mẫu: Hành động + Công nghệ + Kết quả (định lượng).";
            case ANALYTICS -> "Thể hiện rõ dữ liệu, phương pháp phân tích và tác động business bằng KPI.";
            case SALES -> "Nhấn mạnh KPI, doanh thu, tỷ lệ chuyển đổi và quy mô khách hàng.";
            case MARKETING -> "Bổ sung campaign metrics như CTR, CPL, ROAS và kết quả tăng trưởng.";
            case HR -> "Thể hiện rõ quy mô tuyển dụng/nhân sự và mức độ làm chủ quy trình HR.";
            case GENERAL -> "Mô tả kinh nghiệm theo cấu trúc: Bối cảnh + Hành động + Kết quả định lượng.";
        };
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
