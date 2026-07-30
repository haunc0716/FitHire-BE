package com.haunc0716.fithire.service.cvscoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.configuration.AtsV2ScoringProperties;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.service.CvAiClient;
import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsV2ScoreResult;
import com.haunc0716.fithire.service.cvscoring.model.CvJdSemanticAnalysis;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AtsV2FeedbackService {

    private final CvAiClient cvAiClient;
    private final ObjectMapper objectMapper;
    private final AtsV2ScoringProperties weights;

    public AiFeedbackResult generate(
            AtsV2ScoreResult score,
            CvJdSemanticAnalysis semantic,
            String jobDescription,
            Long userId,
            String referenceId
    ) {
        try {
            String rawJson = cvAiClient.generateJson(
                    buildPrompt(score, semantic, jobDescription),
                    AiUseCase.CV_SCORING,
                    userId,
                    referenceId + "::v2-feedback"
            );
            return normalize(objectMapper.readValue(rawJson, AiFeedbackResult.class), score);
        } catch (Exception ignored) {
            return fallback(score);
        }
    }

    private String buildPrompt(
            AtsV2ScoreResult score,
            CvJdSemanticAnalysis semantic,
            String jobDescription
    ) {
        return """
                You are a professional ATS resume reviewer.
                Java has already calculated every score. Never change, recalculate, or contradict these scores.
                Write concise feedback in Vietnamese. Only recommend keywords supported by the candidate's real experience.
                Return ONLY valid JSON:
                {"strengths":["..."],"weaknesses":["..."],"suggestions":["..."]}

                SCORE BREAKDOWN:
                - Overall: %d/100
                - Keyword Match: %d/%d
                - Experience Match: %d/%d
                - Education Match: %d/%d
                - Project & Achievement: %d/%d
                - Skills Coverage: %d/%d
                - Resume Quality: %d/%d
                - Bonus Matching: %d/%d

                MATCHED KEYWORDS: %s
                MISSING KEYWORDS: %s
                SEMANTIC EVIDENCE: %s
                CV EXPERIENCES: %s
                CV PROJECTS: %s
                JOB DESCRIPTION: %s
                """.formatted(
                score.getTotalScore(),
                score.getKeywordScore(), weights.getKeyword(),
                score.getExperienceScore(), weights.getExperience(),
                score.getEducationScore(), weights.getEducation(),
                score.getProjectAchievementScore(), weights.getProjectAchievement(),
                score.getSkillsCoverageScore(), weights.getSkillsCoverage(),
                score.getResumeQualityScore(), weights.getResumeQuality(),
                score.getBonusScore(), weights.getBonus(),
                score.getMatchedKeywords(),
                score.getMissingKeywords(),
                score.getEvidence(),
                semantic.getExperiences(),
                semantic.getProjects(),
                truncate(Objects.requireNonNullElse(jobDescription, ""), 8000)
        );
    }

    private AiFeedbackResult normalize(AiFeedbackResult feedback, AtsV2ScoreResult score) {
        if (feedback == null) {
            return fallback(score);
        }
        List<String> strengths = clean(feedback.getStrengths());
        List<String> weaknesses = clean(feedback.getWeaknesses());
        List<String> suggestions = clean(feedback.getSuggestions());
        AiFeedbackResult fallback = fallback(score);
        return AiFeedbackResult.builder()
                .strengths(strengths.isEmpty() ? fallback.getStrengths() : strengths)
                .weaknesses(weaknesses.isEmpty() ? fallback.getWeaknesses() : weaknesses)
                .suggestions(suggestions.isEmpty() ? fallback.getSuggestions() : suggestions)
                .build();
    }

    private AiFeedbackResult fallback(AtsV2ScoreResult score) {
        List<String> strengths = new ArrayList<>();
        if (score.getKeywordScore() >= 21) strengths.add("CV bao phủ tốt các từ khóa quan trọng trong mô tả công việc.");
        if (score.getExperienceScore() >= 14) strengths.add("Kinh nghiệm có mức độ phù hợp tốt với vị trí mục tiêu.");
        if (score.getResumeQualityScore() >= 7) strengths.add("CV có cấu trúc tương đối rõ ràng và thân thiện với ATS.");
        if (strengths.isEmpty()) strengths.add("CV đã cung cấp dữ liệu nền tảng để đối chiếu với vị trí tuyển dụng.");

        List<String> weaknesses = new ArrayList<>();
        if (!score.getMissingKeywords().isEmpty()) {
            weaknesses.add("Còn thiếu một số từ khóa quan trọng: "
                    + String.join(", ", score.getMissingKeywords().stream().limit(8).toList()) + ".");
        }
        if (score.getProjectAchievementScore() < 9) {
            weaknesses.add("Dự án hoặc thành tích định lượng chưa thể hiện rõ mức độ liên quan tới công việc.");
        }
        if (score.getResumeQualityScore() < 7) {
            weaknesses.add("Cấu trúc và mức độ đầy đủ của CV còn có thể tối ưu thêm cho ATS.");
        }

        List<String> suggestions = new ArrayList<>();
        suggestions.add("Bổ sung các từ khóa còn thiếu chỉ khi chúng phản ánh đúng kinh nghiệm thực tế.");
        suggestions.add("Mô tả kinh nghiệm theo cấu trúc hành động, công nghệ hoặc kỹ năng sử dụng, và kết quả định lượng.");
        suggestions.add("Ưu tiên dự án gần nhất với trách nhiệm và yêu cầu trong mô tả công việc.");
        return AiFeedbackResult.builder()
                .strengths(clean(strengths))
                .weaknesses(clean(weaknesses))
                .suggestions(clean(suggestions))
                .build();
    }

    private List<String> clean(List<String> values) {
        if (values == null) return List.of();
        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .distinct()
                .limit(8)
                .toList();
    }

    private String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
