package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.admin.response.AdminUserExperienceSurveyResponse;
import com.haunc0716.fithire.dto.survey.request.UserExperienceSurveyRequest;
import com.haunc0716.fithire.dto.survey.response.UserExperienceSurveyStatusResponse;
import com.haunc0716.fithire.dto.survey.response.UserExperienceSurveySubmitResponse;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserExperienceSurvey;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.MockInterviewSessionRepository;
import com.haunc0716.fithire.repository.UserExperienceSurveyRepository;
import com.haunc0716.fithire.repository.UserRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserExperienceSurveyService {

    private static final int SURVEY_REWARD_CV_SCANS = 3;

    private final UserExperienceSurveyRepository surveyRepository;
    private final UserRepository userRepository;
    private final MockInterviewSessionRepository sessionRepository;

    @Transactional(readOnly = true)
    public UserExperienceSurveyStatusResponse getMyStatus(Long userId) {
        return surveyRepository.findByUserId(userId)
                .map(survey -> new UserExperienceSurveyStatusResponse(
                        true,
                        survey.getRewardCvScans(),
                        survey.getCreatedAt()
                ))
                .orElseGet(() -> new UserExperienceSurveyStatusResponse(false, 0, null));
    }

    @Transactional
    public UserExperienceSurveySubmitResponse submit(Long userId, UserExperienceSurveyRequest request) {
        if (surveyRepository.existsByUserId(userId)) {
            throw new ApiException(HttpStatus.CONFLICT, "Bạn đã hoàn thành khảo sát trải nghiệm rồi.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng."));

        MockInterviewSession session = null;
        if (request.mockInterviewSessionId() != null) {
            session = sessionRepository.findById(request.mockInterviewSessionId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Không tìm thấy phiên phỏng vấn mô phỏng."));
            if (!session.getUser().getId().equals(userId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "Bạn không có quyền gắn khảo sát với phiên này.");
            }
        }

        UserExperienceSurvey survey = new UserExperienceSurvey();
        survey.setUser(user);
        survey.setMockInterviewSession(session);
        survey.setOverallSatisfaction(request.overallSatisfaction());
        survey.setRecommendationLikelihood(request.recommendationLikelihood());
        survey.setCvAnalysisRating(request.cvAnalysisRating());
        survey.setCvAnalysisUsefulness(request.cvAnalysisUsefulness());
        survey.setMockInterviewRating(request.mockInterviewRating());
        survey.setMockInterviewUsefulness(request.mockInterviewUsefulness());
        survey.setCareerRecommendationRating(request.careerRecommendationRating());
        survey.setCareerRecommendationUsefulness(request.careerRecommendationUsefulness());
        survey.setInterfaceEase(request.interfaceEase());
        survey.setFeatureDiscoverability(request.featureDiscoverability());
        survey.setAiResponseSpeed(request.aiResponseSpeed());
        survey.setAiResultClarity(request.aiResultClarity());
        survey.setLikedMost(trimToNull(request.likedMost()));
        survey.setDissatisfaction(trimToNull(request.dissatisfaction()));
        survey.setDesiredFeatures(trimToNull(request.desiredFeatures()));
        survey.setUserSegment(trimToNull(request.userSegment()));
        survey.setIndustry(trimToNull(request.industry()));
        survey.setRealInterviewExperience(trimToNull(request.realInterviewExperience()));
        survey.setRewardCvScans(SURVEY_REWARD_CV_SCANS);

        UserExperienceSurvey saved = surveyRepository.save(survey);

        int currentBonus = user.getBonusCvScans() == null ? 0 : user.getBonusCvScans();
        user.setBonusCvScans(currentBonus + SURVEY_REWARD_CV_SCANS);
        userRepository.save(user);

        return new UserExperienceSurveySubmitResponse(
                saved.getId(),
                SURVEY_REWARD_CV_SCANS,
                user.getBonusCvScans(),
                saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<AdminUserExperienceSurveyResponse> getLatestForAdmin() {
        return surveyRepository.findTop100ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toAdminResponse)
                .toList();
    }

    private AdminUserExperienceSurveyResponse toAdminResponse(UserExperienceSurvey survey) {
        User user = survey.getUser();
        MockInterviewSession session = survey.getMockInterviewSession();

        return new AdminUserExperienceSurveyResponse(
                survey.getId(),
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                session == null ? null : session.getId(),
                session == null ? null : session.getInterviewType(),
                session == null ? null : session.getLevel(),
                session == null ? null : session.getOverallScore(),
                survey.getOverallSatisfaction(),
                survey.getRecommendationLikelihood(),
                survey.getCvAnalysisRating(),
                survey.getCvAnalysisUsefulness(),
                survey.getMockInterviewRating(),
                survey.getMockInterviewUsefulness(),
                survey.getCareerRecommendationRating(),
                survey.getCareerRecommendationUsefulness(),
                survey.getInterfaceEase(),
                survey.getFeatureDiscoverability(),
                survey.getAiResponseSpeed(),
                survey.getAiResultClarity(),
                survey.getLikedMost(),
                survey.getDissatisfaction(),
                survey.getDesiredFeatures(),
                survey.getUserSegment(),
                survey.getIndustry(),
                survey.getRealInterviewExperience(),
                survey.getRewardCvScans(),
                survey.getCreatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
