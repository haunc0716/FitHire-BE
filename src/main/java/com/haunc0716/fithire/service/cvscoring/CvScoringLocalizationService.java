package com.haunc0716.fithire.service.cvscoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.dto.cvscoring.CvScoringDetailResponse;
import com.haunc0716.fithire.dto.cvscoring.CvScoringLocalizedContentResponse;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.service.InterviewAiClient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class CvScoringLocalizationService {

    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;

    public CvScoringLocalizedContentResponse localize(
            String languageCode,
            List<String> strengths,
            List<String> weaknesses,
            List<String> suggestions,
            List<String> missingKeywords,
            List<String> missingSections,
            List<String> detectedSkills,
            List<CvScoringDetailResponse> details,
            Long userId,
            String referenceId
    ) {
        String normalizedLanguage = normalizeLanguageCode(languageCode);
        if ("vi".equals(normalizedLanguage)) {
            return null;
        }

        TranslationPayload payload = TranslationPayload.builder()
                .strengths(defaultList(strengths))
                .weaknesses(defaultList(weaknesses))
                .suggestions(defaultList(suggestions))
                .missingKeywords(defaultList(missingKeywords))
                .missingSections(defaultList(missingSections))
                .detectedSkills(defaultList(detectedSkills))
                .details(defaultList(details))
                .build();

        try {
            String prompt = buildPrompt(normalizedLanguage, payload);
            String rawJson = interviewAiClient.generateJson(
                    prompt,
                    AiUseCase.CV_SCORING,
                    userId,
                    referenceId + "::localize::" + normalizedLanguage
            );

            TranslationPayload translatedPayload =
                    objectMapper.readValue(rawJson, TranslationPayload.class);

            return CvScoringLocalizedContentResponse.builder()
                    .languageCode(normalizedLanguage)
                    .strengths(defaultList(translatedPayload.getStrengths()))
                    .weaknesses(defaultList(translatedPayload.getWeaknesses()))
                    .suggestions(defaultList(translatedPayload.getSuggestions()))
                    .missingKeywords(defaultList(translatedPayload.getMissingKeywords()))
                    .missingSections(defaultList(translatedPayload.getMissingSections()))
                    .detectedSkills(defaultList(translatedPayload.getDetectedSkills()))
                    .details(defaultList(translatedPayload.getDetails()))
                    .build();
        } catch (Exception exception) {
            log.warn(
                    "Không thể localize CV scoring content sang language={} referenceId={}: {}",
                    normalizedLanguage,
                    referenceId,
                    exception.getMessage()
            );
            return null;
        }
    }

    private String buildPrompt(
            String languageCode,
            TranslationPayload payload
    ) throws Exception {
        return """
                You are a multilingual CV scoring translator.
                Translate the provided JSON payload from Vietnamese into the target language.

                Target language code: %s

                Rules:
                - Return ONLY valid JSON.
                - Keep the same JSON structure and keys.
                - Preserve the number of items as much as possible.
                - Preserve technical terms, product names, metrics, and programming keywords naturally.
                - Translate both list items and criteria labels/feedback.
                - Do not add explanations or markdown.

                JSON payload:
                %s
                """.formatted(languageCode, objectMapper.writeValueAsString(payload));
    }

    private String normalizeLanguageCode(
            String languageCode
    ) {
        if (languageCode == null || languageCode.isBlank()) {
            return "vi";
        }

        return languageCode.trim().toLowerCase();
    }

    private <T> List<T> defaultList(
            List<T> values
    ) {
        return values == null ? List.of() : values;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    private static class TranslationPayload {
        private List<String> strengths;
        private List<String> weaknesses;
        private List<String> suggestions;
        private List<String> missingKeywords;
        private List<String> missingSections;
        private List<String> detectedSkills;
        private List<CvScoringDetailResponse> details;
    }
}
