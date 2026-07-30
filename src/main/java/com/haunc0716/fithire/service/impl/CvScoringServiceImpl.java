package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.AtsV2ScoringProperties;
import com.haunc0716.fithire.dto.cvscoring.CvScoringDetailResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringHistoryItemResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringLocalizedContentResponse;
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
import com.haunc0716.fithire.service.CvAiClient;
import com.haunc0716.fithire.service.UsageTrackingService;
import com.haunc0716.fithire.service.UserService;
import com.haunc0716.fithire.service.cvscoring.AtsV2FeedbackService;
import com.haunc0716.fithire.service.cvscoring.AtsV2ScoringService;
import com.haunc0716.fithire.service.cvscoring.CvJdSemanticAnalysisService;
import com.haunc0716.fithire.service.cvscoring.CvDomainDetectionService;
import com.haunc0716.fithire.service.cvscoring.CvDomainProfileService;
import com.haunc0716.fithire.service.cvscoring.CvLanguageDetector;
import com.haunc0716.fithire.service.cvscoring.CvParsingService;
import com.haunc0716.fithire.service.cvscoring.CvScoringLocalizationService;
import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsV2ScoreResult;
import com.haunc0716.fithire.service.cvscoring.model.CvJdSemanticAnalysis;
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
    private static final int MAX_JD_CHARS = 12000;
    private static final String LIST_SEPARATOR = " || ";
    private static final String DEFAULT_LANGUAGE_CODE = "vi";

    private final CvTextExtractorService cvTextExtractorService;
    private final CvParsingService cvParsingService;
    private final CvDomainDetectionService cvDomainDetectionService;
    private final CvDomainProfileService cvDomainProfileService;
    private final CvLanguageDetector cvLanguageDetector;
    private final CvJdSemanticAnalysisService semanticAnalysisService;
    private final AtsV2ScoringService atsV2ScoringService;
    private final AtsV2FeedbackService atsV2FeedbackService;
    private final CvScoringLocalizationService localizationService;
    private final CvAiClient cvAiClient;
    private final ObjectMapper objectMapper;
    private final AtsV2ScoringProperties scoringWeights;

    private final CvScoringSessionRepository sessionRepository;
    private final CvScoringDetailRepository detailRepository;
    private final CvScoringFeedbackRepository feedbackRepository;

    private final UserService userService;
    private final UsageTrackingService usageTrackingService;

    @Override
    @jakarta.transaction.Transactional
    public CvScoringResponse scoreCv(
            Long userId,
            MultipartFile file,
            String jobDescription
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
        String normalizedJobDescription = truncateText(
                sanitizeForPersistence(Objects.requireNonNullElse(jobDescription, "")),
                MAX_JD_CHARS
        );
        session.setUser(user);
        session.setOriginalFileName(
                sanitizeForPersistence(file.getOriginalFilename())
        );
        session.setFileType(
                sanitizeForPersistence(file.getContentType())
        );
        session.setExtractedText(extractedText);
        session.setJobDescription(normalizedJobDescription);
        session.setScoringVersion(AtsV2ScoreResult.SCORING_VERSION);
        session.setAiProvider(cvAiClient.provider());
        session.setAiModel(cvAiClient.model());
        session.setStatus(CvScoringStatus.PROCESSING);
        sessionRepository.save(session);

        try {
            String scoringText = truncateCvText(extractedText);
            String detectedLanguage = cvLanguageDetector.detect(scoringText);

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

            CvJdSemanticAnalysis semanticAnalysis =
                    semanticAnalysisService.analyze(
                            scoringText,
                            normalizedJobDescription,
                            parsedCvData,
                            userId,
                            session.getId().toString()
                    );

            AtsV2ScoreResult scoreResult =
                    atsV2ScoringService.score(parsedCvData, semanticAnalysis);

            AiFeedbackResult aiFeedbackResult =
                    atsV2FeedbackService.generate(
                            scoreResult,
                            semanticAnalysis,
                            normalizedJobDescription,
                            userId,
                            session.getId().toString()
                    );

            session.setOverallScore(scoreResult.getTotalScore());
            session.setDetectedDomain(domainProfile.getDomain().code());
            session.setDetectedLanguage(detectedLanguage);
            session.setDomainConfidence(domainDetectionResult.getConfidence());
            session.setAppliedRubric(v2RubricCode());
            session.setAnalysisJson(serializeAnalysis(semanticAnalysis));
            session.setStatus(CvScoringStatus.COMPLETED);
            sessionRepository.save(session);

            List<CvScoringDetailResponse> details =
                    saveV2Details(session, scoreResult, DEFAULT_LANGUAGE_CODE);

            saveFeedbacks(session, aiFeedbackResult, DEFAULT_LANGUAGE_CODE);

            CvScoringLocalizedContentResponse localizedContent =
                    buildAndPersistLocalizedContent(
                            session,
                            detectedLanguage,
                            strengthsOf(aiFeedbackResult),
                            weaknessesOf(aiFeedbackResult),
                            suggestionsOf(aiFeedbackResult),
                            defaultList(scoreResult.getMissingKeywords()),
                            defaultList(scoreResult.getMissingSections()),
                            defaultList(scoreResult.getDetectedSkills()),
                            details,
                            userId
                    );

            return buildV2Response(
                    session.getId(),
                    scoreResult,
                    aiFeedbackResult,
                    details,
                    domainProfile,
                    domainDetectionResult.getConfidence(),
                    detectedLanguage,
                    localizedContent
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
                                .scoringVersion(historyItem.getScoringVersion() == null ? 1 : historyItem.getScoringVersion())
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

        CvScoringSession session =
                sessionRepository.findById(sessionId)
                        .orElseThrow(() ->
                                new ApiException(
                                        HttpStatus.NOT_FOUND,
                                        "Không tìm thấy phiên chấm điểm."
                                )
                        );

        List<CvScoringDetail> persistedDetails =
                detailRepository.findBySessionId(sessionId);

        List<CvScoringDetailResponse> details =
                mapCategoryDetailsByLanguage(
                        persistedDetails,
                        DEFAULT_LANGUAGE_CODE
                );

        Integer formatScore = findScoreByKey(persistedDetails, "format", DEFAULT_LANGUAGE_CODE);
        Integer sectionScore = findScoreByKey(persistedDetails, "sections", DEFAULT_LANGUAGE_CODE);
        Integer keywordScore = findScoreByKey(persistedDetails, "keywords", DEFAULT_LANGUAGE_CODE);
        Integer contentScore = findScoreByKey(persistedDetails, "content", DEFAULT_LANGUAGE_CODE);
        Integer scoringVersion = session.getScoringVersion() == null ? 1 : session.getScoringVersion();
        Integer experienceScore = findScoreByKey(persistedDetails, "experience_match", DEFAULT_LANGUAGE_CODE);
        Integer educationScore = findScoreByKey(persistedDetails, "education_match", DEFAULT_LANGUAGE_CODE);
        Integer projectAchievementScore = findScoreByKey(persistedDetails, "project_achievement", DEFAULT_LANGUAGE_CODE);
        Integer skillsCoverageScore = findScoreByKey(persistedDetails, "skills_coverage", DEFAULT_LANGUAGE_CODE);
        Integer resumeQualityScore = findScoreByKey(persistedDetails, "resume_quality", DEFAULT_LANGUAGE_CODE);
        Integer bonusScore = findScoreByKey(persistedDetails, "bonus_matching", DEFAULT_LANGUAGE_CODE);
        if (scoringVersion >= AtsV2ScoreResult.SCORING_VERSION) {
            keywordScore = findScoreByKey(persistedDetails, "keyword_match", DEFAULT_LANGUAGE_CODE);
            formatScore = resumeQualityScore;
            sectionScore = skillsCoverageScore;
            contentScore = projectAchievementScore;
        }

        List<String> missingKeywords =
                parsePersistedList(findFeedbackByKey(persistedDetails, "missing_keywords", DEFAULT_LANGUAGE_CODE));

        List<String> matchedKeywords =
                parsePersistedList(findFeedbackByKey(persistedDetails, "matched_keywords", DEFAULT_LANGUAGE_CODE));

        List<String> missingSections =
                parsePersistedList(findFeedbackByKey(persistedDetails, "missing_sections", DEFAULT_LANGUAGE_CODE));

        List<String> detectedSkills =
                parsePersistedList(findFeedbackByKey(persistedDetails, "detected_skills", DEFAULT_LANGUAGE_CODE));

        List<CvScoringFeedback> feedbacks =
                feedbackRepository.findBySessionId(sessionId);

        List<String> strengths = extractFeedbacks(feedbacks, FeedbackType.STRENGTH, DEFAULT_LANGUAGE_CODE);
        List<String> weaknesses = extractFeedbacks(feedbacks, FeedbackType.WEAKNESS, DEFAULT_LANGUAGE_CODE);
        List<String> suggestions = extractFeedbacks(feedbacks, FeedbackType.IMPROVEMENT, DEFAULT_LANGUAGE_CODE);

        String detectedLanguage =
                normalizeLanguageCode(
                        session.getDetectedLanguage() == null || session.getDetectedLanguage().isBlank()
                                ? cvLanguageDetector.detect(session.getExtractedText())
                                : session.getDetectedLanguage()
                );

        CvScoringLocalizedContentResponse localizedContent =
                buildLocalizedContentFromPersistence(
                        persistedDetails,
                        feedbacks,
                        detectedLanguage
                );

        if (localizedContent == null && !DEFAULT_LANGUAGE_CODE.equals(detectedLanguage)) {
            localizedContent =
                    buildAndPersistLocalizedContent(
                            session,
                            detectedLanguage,
                            strengths,
                            weaknesses,
                            suggestions,
                            missingKeywords,
                            missingSections,
                            detectedSkills,
                            details,
                            userId
                    );
        }

        return CvScoringResponse.builder()
                .sessionId(sessionSummary.getId())
                .totalScore(sessionSummary.getOverallScore())
                .overallScore(sessionSummary.getOverallScore())
                .scoringVersion(scoringVersion)
                .formatScore(formatScore)
                .sectionScore(sectionScore)
                .keywordScore(keywordScore)
                .contentScore(contentScore)
                .experienceScore(experienceScore)
                .educationScore(educationScore)
                .projectAchievementScore(projectAchievementScore)
                .skillsCoverageScore(skillsCoverageScore)
                .resumeQualityScore(resumeQualityScore)
                .bonusScore(bonusScore)
                .detectedDomain(sessionSummary.getDetectedDomain())
                .detectedLanguage(detectedLanguage)
                .domainConfidence(sessionSummary.getDomainConfidence())
                .appliedRubric(sessionSummary.getAppliedRubric())
                .missingKeywords(missingKeywords)
                .matchedKeywords(matchedKeywords)
                .missingSections(missingSections)
                .detectedSkills(detectedSkills)
                .details(details)
                .strengths(strengths)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .recommendations(suggestions)
                .improvements(suggestions)
                .localizedContent(localizedContent)
                .build();
    }

    private CvScoringResponse buildV2Response(
            UUID sessionId,
            AtsV2ScoreResult score,
            AiFeedbackResult feedback,
            List<CvScoringDetailResponse> details,
            CvDomainProfile domainProfile,
            Double domainConfidence,
            String detectedLanguage,
            CvScoringLocalizedContentResponse localizedContent
    ) {
        List<String> strengths = defaultList(feedback.getStrengths());
        List<String> weaknesses = defaultList(feedback.getWeaknesses());
        List<String> suggestions = defaultList(feedback.getSuggestions());

        return CvScoringResponse.builder()
                .sessionId(sessionId)
                .totalScore(score.getTotalScore())
                .overallScore(score.getTotalScore())
                .scoringVersion(AtsV2ScoreResult.SCORING_VERSION)
                // Legacy fields remain populated for older clients.
                .formatScore(score.getResumeQualityScore())
                .sectionScore(score.getSkillsCoverageScore())
                .keywordScore(score.getKeywordScore())
                .contentScore(score.getProjectAchievementScore())
                .experienceScore(score.getExperienceScore())
                .educationScore(score.getEducationScore())
                .projectAchievementScore(score.getProjectAchievementScore())
                .skillsCoverageScore(score.getSkillsCoverageScore())
                .resumeQualityScore(score.getResumeQualityScore())
                .bonusScore(score.getBonusScore())
                .detectedDomain(domainProfile.getDomain().code())
                .detectedLanguage(detectedLanguage)
                .domainConfidence(domainConfidence)
                .appliedRubric(v2RubricCode())
                .matchedKeywords(defaultList(score.getMatchedKeywords()))
                .missingKeywords(defaultList(score.getMissingKeywords()))
                .missingSections(defaultList(score.getMissingSections()))
                .detectedSkills(defaultList(score.getDetectedSkills()))
                .details(details)
                .strengths(strengths)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .recommendations(suggestions)
                .improvements(suggestions)
                .localizedContent(localizedContent)
                .build();
    }

    private CvScoringResponse buildResponse(
            UUID sessionId,
            AtsAnalysisResult atsAnalysisResult,
            AiFeedbackResult aiFeedbackResult,
            List<CvScoringDetailResponse> details,
            CvDomainProfile domainProfile,
            Double domainConfidence,
            String detectedLanguage,
            CvScoringLocalizedContentResponse localizedContent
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
                .detectedLanguage(detectedLanguage)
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
                .localizedContent(localizedContent)
                .build();
    }

    private List<CvScoringDetailResponse> saveDetails(
            CvScoringSession session,
            AtsAnalysisResult atsAnalysisResult,
            CvDomainProfile domainProfile,
            String languageCode
    ) {

        List<CvScoringDetailResponse> responses = new ArrayList<>();

        responses.add(
                saveCategoryDetail(
                        session,
                        "format",
                        "Định dạng",
                        atsAnalysisResult.getFormatScore(),
                        buildFormatFeedback(atsAnalysisResult.getFormatScore()),
                        "Ưu tiên bố cục một cột, tiêu đề rõ ràng, hạn chế icon và trang trí rườm rà.",
                        languageCode
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "sections",
                        "Cấu trúc mục",
                        atsAnalysisResult.getSectionScore(),
                        buildSectionFeedback(atsAnalysisResult.getMissingSections()),
                        "Đảm bảo có đủ các mục: Kỹ năng, Kinh nghiệm, Học vấn, Dự án, Tóm tắt nghề nghiệp.",
                        languageCode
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
                        "Bổ sung từ khóa đúng ngữ cảnh kinh nghiệm thực tế theo domain " + domainProfile.getDomain().label().toLowerCase(Locale.ROOT) + ".",
                        languageCode
                )
        );

        responses.add(
                saveCategoryDetail(
                        session,
                        "content",
                        "Chất lượng nội dung",
                        atsAnalysisResult.getContentScore(),
                        buildContentFeedback(atsAnalysisResult.getContentIssues(), domainProfile),
                        buildContentSuggestion(domainProfile),
                        languageCode
                )
        );

        saveListDetail(session, "missing_keywords", "Từ khóa thiếu", atsAnalysisResult.getMissingKeywords(), languageCode);
        saveListDetail(session, "missing_sections", "Mục còn thiếu", atsAnalysisResult.getMissingSections(), languageCode);
        saveListDetail(session, "detected_skills", "Kỹ năng phát hiện", atsAnalysisResult.getDetectedSkills(), languageCode);

        return responses;
    }

    private List<CvScoringDetailResponse> saveV2Details(
            CvScoringSession session,
            AtsV2ScoreResult score,
            String languageCode
    ) {
        List<CvScoringDetailResponse> responses = new ArrayList<>();
        responses.add(saveCategoryDetail(
                session, "keyword_match", "Độ khớp từ khóa",
                score.getKeywordScore(), scoringWeights.getKeyword(),
                "So khớp từ khóa bắt buộc và ưu tiên trong JD bằng tên chuẩn và nhóm từ đồng nghĩa.",
                "Chỉ bổ sung từ khóa còn thiếu khi chúng đúng với kinh nghiệm thực tế.", languageCode
        ));
        responses.add(saveCategoryDetail(
                session, "experience_match", "Độ phù hợp kinh nghiệm",
                score.getExperienceScore(), scoringWeights.getExperience(),
                "Đánh giá mức độ phù hợp về số năm, vai trò, trách nhiệm và lĩnh vực.",
                "Làm rõ phạm vi trách nhiệm và kết quả đạt được ở các vị trí liên quan.", languageCode
        ));
        responses.add(saveCategoryDetail(
                session, "education_match", "Độ phù hợp học vấn",
                score.getEducationScore(), scoringWeights.getEducation(),
                "Đối chiếu bằng cấp và chuyên ngành với yêu cầu tuyển dụng.",
                "Nêu rõ chuyên ngành, chương trình học hoặc môn học liên quan nếu phù hợp.", languageCode
        ));
        responses.add(saveCategoryDetail(
                session, "project_achievement", "Dự án & thành tích",
                score.getProjectAchievementScore(), scoringWeights.getProjectAchievement(),
                "Kết hợp mức độ liên quan của dự án và chất lượng thành tích định lượng.",
                "Ưu tiên dự án gần với JD và mô tả kết quả bằng số liệu có thể kiểm chứng.", languageCode
        ));
        responses.add(saveCategoryDetail(
                session, "skills_coverage", "Mức độ bao phủ kỹ năng",
                score.getSkillsCoverageScore(), scoringWeights.getSkillsCoverage(),
                "Tỷ lệ kỹ năng bắt buộc và ưu tiên trong JD được CV bao phủ.",
                "Sắp xếp kỹ năng theo mức độ liên quan với vị trí mục tiêu.", languageCode
        ));
        responses.add(saveCategoryDetail(
                session, "resume_quality", "Chất lượng CV",
                score.getResumeQualityScore(), scoringWeights.getResumeQuality(),
                "Chấm bằng Java dựa trên cấu trúc mục, liên hệ, số liệu và khả năng đọc của ATS.",
                "Dùng bố cục rõ ràng, tiêu đề chuẩn và mô tả thành tích bằng bullet.", languageCode
        ));
        responses.add(saveCategoryDetail(
                session, "bonus_matching", "Điểm cộng phù hợp",
                score.getBonusScore(), scoringWeights.getBonus(),
                "Đánh giá chứng chỉ, ngoại ngữ, giải thưởng và yêu cầu ưu tiên trong JD.",
                "Chỉ đưa vào các chứng chỉ và năng lực có bằng chứng thực tế.", languageCode
        ));

        saveListDetail(session, "matched_keywords", "Từ khóa phù hợp", score.getMatchedKeywords(), languageCode);
        saveListDetail(session, "missing_keywords", "Từ khóa thiếu", score.getMissingKeywords(), languageCode);
        saveListDetail(session, "missing_sections", "Mục còn thiếu", score.getMissingSections(), languageCode);
        saveListDetail(session, "detected_skills", "Kỹ năng phát hiện", score.getDetectedSkills(), languageCode);
        saveListDetail(session, "scoring_evidence", "Bằng chứng chấm điểm", score.getEvidence(), languageCode);
        return responses;
    }

    private CvScoringDetailResponse saveCategoryDetail(
            CvScoringSession session,
            String criteriaKey,
            String criteriaName,
            Integer score,
            String feedback,
            String suggestion,
            String languageCode
    ) {
        return saveCategoryDetail(
                session,
                criteriaKey,
                criteriaName,
                score,
                null,
                feedback,
                suggestion,
                languageCode
        );
    }

    private CvScoringDetailResponse saveCategoryDetail(
            CvScoringSession session,
            String criteriaKey,
            String criteriaName,
            Integer score,
            Integer maxScore,
            String feedback,
            String suggestion,
            String languageCode
    ) {

        CvScoringDetail detail = new CvScoringDetail();
        detail.setSession(session);
        detail.setCriteriaKey(criteriaKey);
        detail.setCriteriaName(criteriaName);
        detail.setScore(score);
        detail.setMaxScore(maxScore);
        detail.setLanguageCode(normalizeLanguageCode(languageCode));
        detail.setFeedback(sanitizeForPersistence(feedback));
        detail.setSuggestion(sanitizeForPersistence(suggestion));
        detailRepository.save(detail);

        return CvScoringDetailResponse.builder()
                .criteriaKey(criteriaKey)
                .criteriaName(criteriaName)
                .score(score)
                .maxScore(maxScore)
                .feedback(feedback)
                .suggestion(suggestion)
                .build();
    }

    private void saveListDetail(
            CvScoringSession session,
            String criteriaKey,
            String criteriaName,
            List<String> values,
            String languageCode
    ) {

        CvScoringDetail detail = new CvScoringDetail();
        detail.setSession(session);
        detail.setCriteriaKey(criteriaKey);
        detail.setCriteriaName(criteriaName);
        detail.setScore(null);
        detail.setLanguageCode(normalizeLanguageCode(languageCode));
        detail.setFeedback(joinForPersistence(values));
        detail.setSuggestion(null);
        detailRepository.save(detail);
    }

    private void saveFeedbacks(
            CvScoringSession session,
            AiFeedbackResult aiFeedbackResult,
            String languageCode
    ) {

        saveFeedbackList(session, aiFeedbackResult.getStrengths(), FeedbackType.STRENGTH, languageCode);
        saveFeedbackList(session, aiFeedbackResult.getWeaknesses(), FeedbackType.WEAKNESS, languageCode);
        saveFeedbackList(session, aiFeedbackResult.getSuggestions(), FeedbackType.IMPROVEMENT, languageCode);
    }

    private void saveFeedbackList(
            CvScoringSession session,
            List<String> items,
            FeedbackType type,
            String languageCode
    ) {

        for (String item : defaultList(items)) {
            if (item == null || item.isBlank()) {
                continue;
            }

            CvScoringFeedback feedback = new CvScoringFeedback();
            feedback.setSession(session);
            feedback.setFeedbackType(type);
            feedback.setLanguageCode(normalizeLanguageCode(languageCode));
            feedback.setContent(
                    sanitizeForPersistence(item.trim())
            );
            feedbackRepository.save(feedback);
        }
    }

    private List<String> extractFeedbacks(
            List<CvScoringFeedback> feedbacks,
            FeedbackType type,
            String languageCode
    ) {

        return defaultList(feedbacks)
                .stream()
                .filter(item -> item.getFeedbackType() == type)
                .filter(item -> matchesLanguageCode(item.getLanguageCode(), languageCode))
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
                "content".equalsIgnoreCase(criteriaKey) ||
                "keyword_match".equalsIgnoreCase(criteriaKey) ||
                "experience_match".equalsIgnoreCase(criteriaKey) ||
                "education_match".equalsIgnoreCase(criteriaKey) ||
                "project_achievement".equalsIgnoreCase(criteriaKey) ||
                "skills_coverage".equalsIgnoreCase(criteriaKey) ||
                "resume_quality".equalsIgnoreCase(criteriaKey) ||
                "bonus_matching".equalsIgnoreCase(criteriaKey);
    }

    private Integer findScoreByKey(
            List<CvScoringDetail> details,
            String key,
            String languageCode
    ) {

        for (CvScoringDetail detail : defaultList(details)) {
            if (key.equalsIgnoreCase(detail.getCriteriaKey()) &&
                    matchesLanguageCode(detail.getLanguageCode(), languageCode)) {
                return detail.getScore();
            }
        }

        return null;
    }

    private String findFeedbackByKey(
            List<CvScoringDetail> details,
            String key,
            String languageCode
    ) {

        for (CvScoringDetail detail : defaultList(details)) {
            if (key.equalsIgnoreCase(detail.getCriteriaKey()) &&
                    matchesLanguageCode(detail.getLanguageCode(), languageCode)) {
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

    private CvScoringLocalizedContentResponse buildAndPersistLocalizedContent(
            CvScoringSession session,
            String detectedLanguage,
            List<String> strengths,
            List<String> weaknesses,
            List<String> suggestions,
            List<String> missingKeywords,
            List<String> missingSections,
            List<String> detectedSkills,
            List<CvScoringDetailResponse> details,
            Long userId
    ) {
        String normalizedLanguage = normalizeLanguageCode(detectedLanguage);
        if (DEFAULT_LANGUAGE_CODE.equals(normalizedLanguage)) {
            return null;
        }

        CvScoringLocalizedContentResponse localizedContent =
                localizationService.localize(
                        normalizedLanguage,
                        strengths,
                        weaknesses,
                        suggestions,
                        missingKeywords,
                        missingSections,
                        detectedSkills,
                        details,
                        userId,
                        session.getId().toString()
                );

        if (localizedContent == null) {
            return null;
        }

        persistLocalizedContent(session, localizedContent);
        return localizedContent;
    }

    private void persistLocalizedContent(
            CvScoringSession session,
            CvScoringLocalizedContentResponse localizedContent
    ) {
        String languageCode = normalizeLanguageCode(localizedContent.getLanguageCode());

        saveLocalizedDetails(session, localizedContent.getDetails(), languageCode);
        saveListDetail(session, "missing_keywords", "Missing keywords", localizedContent.getMissingKeywords(), languageCode);
        saveListDetail(session, "missing_sections", "Missing sections", localizedContent.getMissingSections(), languageCode);
        saveListDetail(session, "detected_skills", "Detected skills", localizedContent.getDetectedSkills(), languageCode);

        AiFeedbackResult localizedFeedback = AiFeedbackResult.builder()
                .strengths(localizedContent.getStrengths())
                .weaknesses(localizedContent.getWeaknesses())
                .suggestions(localizedContent.getSuggestions())
                .build();
        saveFeedbacks(session, localizedFeedback, languageCode);
    }

    private void saveLocalizedDetails(
            CvScoringSession session,
            List<CvScoringDetailResponse> details,
            String languageCode
    ) {
        for (CvScoringDetailResponse detailResponse : defaultList(details)) {
            if (!isCategoryDetail(detailResponse.getCriteriaKey())) {
                continue;
            }

            saveCategoryDetail(
                    session,
                    detailResponse.getCriteriaKey(),
                    detailResponse.getCriteriaName(),
                    detailResponse.getScore(),
                    detailResponse.getMaxScore(),
                    detailResponse.getFeedback(),
                    detailResponse.getSuggestion(),
                    languageCode
            );
        }
    }

    private CvScoringLocalizedContentResponse buildLocalizedContentFromPersistence(
            List<CvScoringDetail> details,
            List<CvScoringFeedback> feedbacks,
            String languageCode
    ) {
        String normalizedLanguage = normalizeLanguageCode(languageCode);
        if (DEFAULT_LANGUAGE_CODE.equals(normalizedLanguage)) {
            return null;
        }

        List<CvScoringDetailResponse> localizedDetails =
                mapCategoryDetailsByLanguage(details, normalizedLanguage);
        List<String> localizedStrengths =
                extractFeedbacks(feedbacks, FeedbackType.STRENGTH, normalizedLanguage);
        List<String> localizedWeaknesses =
                extractFeedbacks(feedbacks, FeedbackType.WEAKNESS, normalizedLanguage);
        List<String> localizedSuggestions =
                extractFeedbacks(feedbacks, FeedbackType.IMPROVEMENT, normalizedLanguage);
        List<String> localizedMissingKeywords =
                parsePersistedList(findFeedbackByKey(details, "missing_keywords", normalizedLanguage));
        List<String> localizedMissingSections =
                parsePersistedList(findFeedbackByKey(details, "missing_sections", normalizedLanguage));
        List<String> localizedDetectedSkills =
                parsePersistedList(findFeedbackByKey(details, "detected_skills", normalizedLanguage));

        boolean hasLocalizedData =
                !localizedDetails.isEmpty() ||
                        !localizedStrengths.isEmpty() ||
                        !localizedWeaknesses.isEmpty() ||
                        !localizedSuggestions.isEmpty() ||
                        !localizedMissingKeywords.isEmpty() ||
                        !localizedMissingSections.isEmpty() ||
                        !localizedDetectedSkills.isEmpty();

        if (!hasLocalizedData) {
            return null;
        }

        return CvScoringLocalizedContentResponse.builder()
                .languageCode(normalizedLanguage)
                .details(localizedDetails)
                .strengths(localizedStrengths)
                .weaknesses(localizedWeaknesses)
                .suggestions(localizedSuggestions)
                .missingKeywords(localizedMissingKeywords)
                .missingSections(localizedMissingSections)
                .detectedSkills(localizedDetectedSkills)
                .build();
    }

    private List<CvScoringDetailResponse> mapCategoryDetailsByLanguage(
            List<CvScoringDetail> persistedDetails,
            String languageCode
    ) {
        return defaultList(persistedDetails).stream()
                .filter(detail -> isCategoryDetail(detail.getCriteriaKey()))
                .filter(detail -> matchesLanguageCode(detail.getLanguageCode(), languageCode))
                .map(detail ->
                        CvScoringDetailResponse.builder()
                                .criteriaKey(detail.getCriteriaKey())
                                 .criteriaName(detail.getCriteriaName())
                                 .score(detail.getScore())
                                 .maxScore(detail.getMaxScore())
                                 .feedback(detail.getFeedback())
                                .suggestion(detail.getSuggestion())
                                .build()
                )
                .toList();
    }

    private boolean matchesLanguageCode(
            String persistedLanguageCode,
            String requestedLanguageCode
    ) {
        String normalizedRequested = normalizeLanguageCode(requestedLanguageCode);
        String normalizedPersisted = normalizeLanguageCode(persistedLanguageCode);

        if (DEFAULT_LANGUAGE_CODE.equals(normalizedRequested)) {
            return persistedLanguageCode == null || persistedLanguageCode.isBlank() || DEFAULT_LANGUAGE_CODE.equals(normalizedPersisted);
        }

        return normalizedRequested.equals(normalizedPersisted);
    }

    private String normalizeLanguageCode(
            String languageCode
    ) {
        if (languageCode == null || languageCode.isBlank()) {
            return DEFAULT_LANGUAGE_CODE;
        }

        return languageCode.trim().toLowerCase(Locale.ROOT);
    }

    private List<String> strengthsOf(
            AiFeedbackResult aiFeedbackResult
    ) {
        return defaultList(aiFeedbackResult.getStrengths());
    }

    private List<String> weaknessesOf(
            AiFeedbackResult aiFeedbackResult
    ) {
        return defaultList(aiFeedbackResult.getWeaknesses());
    }

    private List<String> suggestionsOf(
            AiFeedbackResult aiFeedbackResult
    ) {
        return defaultList(aiFeedbackResult.getSuggestions());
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
        return truncateText(cvText, MAX_CV_CHARS);
    }

    private String truncateText(
            String value,
            int maxLength
    ) {
        if (value == null || value.length() <= maxLength) {
            return value == null ? "" : value;
        }
        return value.substring(0, maxLength);
    }

    private String serializeAnalysis(
            CvJdSemanticAnalysis semanticAnalysis
    ) {
        try {
            return sanitizeForPersistence(objectMapper.writeValueAsString(semanticAnalysis));
        } catch (Exception ignored) {
            return "{}";
        }
    }

    private String v2RubricCode() {
        return "ATS_V2_HYBRID_%d_%d_%d_%d_%d_%d_%d".formatted(
                scoringWeights.getKeyword(),
                scoringWeights.getExperience(),
                scoringWeights.getEducation(),
                scoringWeights.getProjectAchievement(),
                scoringWeights.getSkillsCoverage(),
                scoringWeights.getResumeQuality(),
                scoringWeights.getBonus()
        );
    }

    private <T> List<T> defaultList(
            List<T> values
    ) {
        return values == null ? List.of() : values;
    }
}
