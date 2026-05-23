package com.haunc0716.fithire.service.cvscoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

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
            Long userId,
            String referenceId
    ) {

        String prompt = buildPrompt(atsAnalysisResult);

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

            return normalizeFeedback(feedbackResult, atsAnalysisResult);
        } catch (Exception ignored) {
            return fallbackFeedback(atsAnalysisResult);
        }
    }

    private String buildPrompt(
            AtsAnalysisResult atsAnalysisResult
    ) {

        return """
                Ban la chuyen gia ATS Resume Reviewer.
                Nhiem vu cua ban: viet nhan xet CV NGAN GON, TU NHIEN, CHUYEN NGHIEP bang TIENG VIET.

                Du lieu ATS:
                - Total Score: %d
                - Format Score: %d
                - Section Score: %d
                - Keyword Score: %d
                - Content Score: %d
                - Missing Keywords: %s
                - Missing Sections: %s
                - Detected Skills: %s
                - Content Issues: %s

                Hay tao phan hoi dang JSON voi dung schema:
                {
                  "strengths": ["..."],
                  "weaknesses": ["..."],
                  "suggestions": ["..."]
                }

                Quy tac:
                - strengths: 2-4 y, ro rang, tich cuc nhung thuc te.
                - weaknesses: 2-4 y, neu diem yeu cu the.
                - suggestions: 3-6 y, hanh dong cu the, uu tien tang ATS score.
                - Khong them key nao khac.
                - Khong markdown, khong giai thich them.
                - Return ONLY valid JSON.
                """.formatted(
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
            AtsAnalysisResult atsAnalysisResult
    ) {

        if (feedbackResult == null) {
            return fallbackFeedback(atsAnalysisResult);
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
            suggestions = buildFallbackSuggestions(atsAnalysisResult);
        }

        return AiFeedbackResult.builder()
                .strengths(strengths)
                .weaknesses(weaknesses)
                .suggestions(suggestions)
                .build();
    }

    private AiFeedbackResult fallbackFeedback(
            AtsAnalysisResult atsAnalysisResult
    ) {

        return AiFeedbackResult.builder()
                .strengths(sanitizeLines(atsAnalysisResult.getStrengths()))
                .weaknesses(sanitizeLines(atsAnalysisResult.getWeaknesses()))
                .suggestions(buildFallbackSuggestions(atsAnalysisResult))
                .build();
    }

    private List<String> buildFallbackSuggestions(
            AtsAnalysisResult atsAnalysisResult
    ) {

        List<String> suggestions = new ArrayList<>();

        if (!sanitizeLines(atsAnalysisResult.getMissingSections()).isEmpty()) {
            suggestions.add("Bo sung day du cac muc con thieu: " + joinList(atsAnalysisResult.getMissingSections()) + ".");
        }

        if (!sanitizeLines(atsAnalysisResult.getMissingKeywords()).isEmpty()) {
            suggestions.add("Can nhac them cac tu khoa con thieu neu co kinh nghiem thuc te: " + joinList(atsAnalysisResult.getMissingKeywords()) + ".");
        }

        if (!sanitizeLines(atsAnalysisResult.getContentIssues()).isEmpty()) {
            suggestions.addAll(
                    sanitizeLines(atsAnalysisResult.getContentIssues())
                            .stream()
                            .limit(3)
                            .toList()
            );
        }

        suggestions.add("Viet moi kinh nghiem theo mau: hanh dong + cong nghe + ket qua dinh luong.");

        return sanitizeLines(suggestions);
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
                .limit(8)
                .toList();
    }

    private String joinList(
            List<String> values
    ) {

        List<String> safeValues = sanitizeLines(values);
        if (safeValues.isEmpty()) {
            return "(none)";
        }

        return String.join(", ", safeValues);
    }
}
