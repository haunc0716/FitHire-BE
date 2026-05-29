package com.haunc0716.fithire.service.cvscoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.enums.CvDomain;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class DefaultAiFeedbackService
        implements AiFeedbackService {

    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;

    @Override
    public AiFeedbackResult generateFeedback(
            AtsAnalysisResult atsAnalysisResult,
            String jobDescription,
            CvDomainProfile domainProfile,
            Long userId,
            String referenceId
    ) {

        String prompt = buildPrompt(atsAnalysisResult, domainProfile);

        try {
            String rawJson =
                    interviewAiClient.generateJson(
                            prompt,
                            AiUseCase.CV_SCORING,
                            userId,
                            referenceId
                    );

            AiFeedbackResult feedbackResult =
                    objectMapper.readValue(rawJson, AiFeedbackResult.class);

            return normalizeFeedback(feedbackResult, atsAnalysisResult, domainProfile);
        } catch (Exception ignored) {
            return fallbackFeedback(atsAnalysisResult, domainProfile);
        }
    }

    private String buildPrompt(
            AtsAnalysisResult atsAnalysisResult,
            CvDomainProfile domainProfile
    ) {
        return """
                Bạn là chuyên gia ATS Resume Reviewer cho CV lĩnh vực %s.
                Nhiệm vụ: viết nhận xét CV NGẮN GỌN, TỰ NHIÊN, CHUYÊN NGHIỆP bằng TIẾNG VIỆT có dấu.

                Trọng tâm theo domain:
                %s

                Dữ liệu ATS:
                - Total Score: %d
                - Format Score: %d
                - Section Score: %d
                - Keyword Score: %d
                - Content Score: %d
                - Missing Keywords: %s
                - Missing Sections: %s
                - Detected Skills: %s
                - Content Issues: %s

                Hãy tạo phản hồi đúng JSON schema:
                {
                  "strengths": ["..."],
                  "weaknesses": ["..."],
                  "suggestions": ["..."]
                }

                Quy tắc:
                - strengths: 2-4 ý, rõ ràng, tích cực nhưng thực tế.
                - weaknesses: 2-4 ý, nêu điểm yếu cụ thể theo đúng domain.
                - suggestions: 3-6 ý, hành động cụ thể, ưu tiên tăng ATS score.
                - Không thêm key nào khác.
                - Không markdown, không giải thích thêm.
                - Return ONLY valid JSON.
                """.formatted(
                domainProfile.getDomain().label(),
                toFocusLines(domainProfile.getAiFocusAreas()),
                atsAnalysisResult.getTotalScore(),
                atsAnalysisResult.getFormatScore(),
                atsAnalysisResult.getSectionScore(),
                atsAnalysisResult.getKeywordScore(),
                atsAnalysisResult.getContentScore(),
                joinList(atsAnalysisResult.getMissingKeywords()),
                joinList(atsAnalysisResult.getMissingSections()),
                joinList(atsAnalysisResult.getDetectedSkills()),
                joinList(atsAnalysisResult.getContentIssues())
        );
    }

    private AiFeedbackResult normalizeFeedback(
            AiFeedbackResult feedbackResult,
            AtsAnalysisResult atsAnalysisResult,
            CvDomainProfile domainProfile
    ) {
        if (feedbackResult == null) {
            return fallbackFeedback(atsAnalysisResult, domainProfile);
        }

        List<String> strengths = sanitizeLines(feedbackResult.getStrengths());
        List<String> weaknesses = sanitizeLines(feedbackResult.getWeaknesses());
        List<String> suggestions = sanitizeLines(feedbackResult.getSuggestions());

        if (strengths.isEmpty()) {
            strengths = sanitizeLines(atsAnalysisResult.getStrengths());
        }
        if (weaknesses.isEmpty()) {
            weaknesses = sanitizeLines(atsAnalysisResult.getWeaknesses());
        }
        if (suggestions.isEmpty()) {
            suggestions = buildFallbackSuggestions(atsAnalysisResult, domainProfile);
        }

        return AiFeedbackResult.builder()
                .strengths(strengths)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .build();
    }

    private AiFeedbackResult fallbackFeedback(
            AtsAnalysisResult atsAnalysisResult,
            CvDomainProfile domainProfile
    ) {
        return AiFeedbackResult.builder()
                .strengths(sanitizeLines(atsAnalysisResult.getStrengths()))
                .weaknesses(sanitizeLines(atsAnalysisResult.getWeaknesses()))
                .suggestions(buildFallbackSuggestions(atsAnalysisResult, domainProfile))
                .build();
    }

    private List<String> buildFallbackSuggestions(
            AtsAnalysisResult atsAnalysisResult,
            CvDomainProfile domainProfile
    ) {
        List<String> suggestions = new ArrayList<>();

        if (!sanitizeLines(atsAnalysisResult.getMissingSections()).isEmpty()) {
            suggestions.add("Bổ sung đầy đủ các mục còn thiếu: " + joinList(atsAnalysisResult.getMissingSections()) + ".");
        }

        if (!sanitizeLines(atsAnalysisResult.getMissingKeywords()).isEmpty()) {
            suggestions.add("Bổ sung từ khóa theo domain " + domainProfile.getDomain().label().toLowerCase(Locale.ROOT) + " nếu có kinh nghiệm thực tế: " + joinList(atsAnalysisResult.getMissingKeywords()) + ".");
        }

        if (!sanitizeLines(atsAnalysisResult.getContentIssues()).isEmpty()) {
            suggestions.addAll(
                    sanitizeLines(atsAnalysisResult.getContentIssues())
                            .stream()
                            .limit(3)
                            .toList()
            );
        }

        suggestions.add(defaultDomainSuggestion(domainProfile.getDomain()));
        return sanitizeLines(suggestions);
    }

    private String defaultDomainSuggestion(
            CvDomain domain
    ) {
        return switch (domain) {
            case TECH -> "Viết kinh nghiệm theo mẫu: Hành động + Công nghệ + Kết quả định lượng (hiệu năng/quy mô).";
            case ANALYTICS -> "Nêu rõ dữ liệu đầu vào, phương pháp phân tích và tác động business bằng KPI cụ thể.";
            case SALES -> "Nêu rõ KPI, doanh thu, tỷ lệ chuyển đổi và quy mô tệp khách hàng bạn phụ trách.";
            case MARKETING -> "Bổ sung campaign metrics như CTR, CPL, ROAS và kết quả tăng trưởng theo từng kênh.";
            case HR -> "Thể hiện rõ quy mô tuyển dụng/nhân sự, time-to-hire và mức độ ownership quy trình HR.";
            case GENERAL -> "Viết kinh nghiệm theo cấu trúc: Bối cảnh + Hành động + Kết quả định lượng.";
        };
    }

    private String toFocusLines(
            List<String> focusAreas
    ) {
        List<String> safeAreas = sanitizeLines(focusAreas);
        if (safeAreas.isEmpty()) {
            return "- Tập trung vào mức độ rõ ràng, số liệu và tính phù hợp của CV.";
        }

        List<String> lines = new ArrayList<>();
        for (String area : safeAreas) {
            lines.add("- " + area);
        }
        return String.join("\n", lines);
    }

    private List<String> sanitizeLines(
            List<String> lines
    ) {
        if (lines == null) {
            return List.of();
        }

        return lines.stream()
                .map(line -> line == null ? "" : line.trim())
                .filter(line -> !line.isBlank())
                .distinct()
                .limit(10)
                .toList();
    }

    private String joinList(
            List<String> values
    ) {
        List<String> safeValues = sanitizeLines(values);
        if (safeValues.isEmpty()) {
            return "(không có)";
        }

        return String.join(", ", safeValues);
    }
}
