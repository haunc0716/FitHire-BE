package com.haunc0716.fithire.service.cvscoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.enums.CvDomain;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainDetectionResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DefaultCvDomainDetectionService
        implements CvDomainDetectionService {

    private static final int RULE_DELTA_THRESHOLD = 5;
    private static final double MIN_AI_CONFIDENCE = 0.55;

    private final CvDomainProfileService cvDomainProfileService;
    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;

    @Override
    public CvDomainDetectionResult detect(
            String cvText,
            Long userId,
            String referenceId
    ) {

        String normalizedText = normalize(cvText);

        List<DomainScore> ranking = buildDomainRanking(normalizedText);

        DomainScore top = ranking.isEmpty() ? new DomainScore(CvDomain.GENERAL, 0) : ranking.get(0);
        DomainScore second = ranking.size() >= 2 ? ranking.get(1) : new DomainScore(CvDomain.GENERAL, 0);
        int delta = top.score() - second.score();

        if (top.score() > 0 && delta >= RULE_DELTA_THRESHOLD) {
            return CvDomainDetectionResult.builder()
                    .domain(top.domain())
                    .confidence(calculateRuleConfidence(top.score(), second.score()))
                    .detectionMethod("RULE")
                    .aiFallbackUsed(false)
                    .topScore(top.score())
                    .secondScore(second.score())
                    .build();
        }

        DomainClassificationPayload aiPayload =
                classifyByAi(
                        cvText,
                        top,
                        second,
                        userId,
                        referenceId
                );

        if (aiPayload != null) {
            CvDomain aiDomain = CvDomain.fromCode(aiPayload.domain);
            double aiConfidence = clampConfidence(aiPayload.confidence);

            if (aiDomain != CvDomain.GENERAL &&
                    aiConfidence >= MIN_AI_CONFIDENCE) {
                return CvDomainDetectionResult.builder()
                        .domain(aiDomain)
                        .confidence(aiConfidence)
                        .detectionMethod("AI")
                        .aiFallbackUsed(true)
                        .topScore(top.score())
                        .secondScore(second.score())
                        .build();
            }
        }

        CvDomain fallbackDomain;
        double fallbackConfidence;

        if (top.score() == 0 || delta <= 1) {
            fallbackDomain = CvDomain.GENERAL;
            fallbackConfidence = 0.45;
        } else if (delta < RULE_DELTA_THRESHOLD) {
            fallbackDomain = CvDomain.GENERAL;
            fallbackConfidence = 0.55;
        } else {
            fallbackDomain = top.domain();
            fallbackConfidence = calculateRuleConfidence(top.score(), second.score());
        }

        return CvDomainDetectionResult.builder()
                .domain(fallbackDomain)
                .confidence(fallbackConfidence)
                .detectionMethod("FALLBACK")
                .aiFallbackUsed(true)
                .topScore(top.score())
                .secondScore(second.score())
                .build();
    }

    private List<DomainScore> buildDomainRanking(
            String normalizedText
    ) {
        List<DomainScore> scores = new ArrayList<>();

        for (CvDomainProfile profile : cvDomainProfileService.getAllProfiles()) {
            if (profile.getDomain() == CvDomain.GENERAL) {
                continue;
            }

            int score =
                    scoreByKeywords(
                            normalizedText,
                            profile.getDetectionKeywords()
                    );

            scores.add(new DomainScore(profile.getDomain(), score));
        }

        scores.sort((left, right) -> Integer.compare(right.score(), left.score()));
        return scores;
    }

    private int scoreByKeywords(
            String normalizedText,
            List<String> keywords
    ) {
        Set<String> uniqueKeywords = new LinkedHashSet<>();
        for (String keyword : defaultList(keywords)) {
            String normalizedKeyword = normalize(keyword);
            if (!normalizedKeyword.isBlank()) {
                uniqueKeywords.add(normalizedKeyword);
            }
        }

        int score = 0;

        for (String keyword : uniqueKeywords) {
            if (normalizedText.contains(keyword)) {
                score += keyword.contains(" ") ? 2 : 1;
            }
        }

        return score;
    }

    private DomainClassificationPayload classifyByAi(
            String cvText,
            DomainScore top,
            DomainScore second,
            Long userId,
            String referenceId
    ) {
        try {
            String prompt = """
                    Bạn là chuyên gia phân loại CV.
                    Hãy phân loại CV vào ĐÚNG MỘT domain:
                    - tech
                    - analytics
                    - sales
                    - marketing
                    - hr
                    - general

                    Quy tắc:
                    - Nếu CV quá chung chung, không đủ tín hiệu ngành, hoặc trộn nhiều ngành gần ngang nhau thì chọn "general".
                    - confidence là số từ 0 đến 1.
                    - Trả về JSON hợp lệ duy nhất theo schema:
                    {
                      "domain": "tech|analytics|sales|marketing|hr|general",
                      "confidence": 0.0,
                      "reason": "ngắn gọn"
                    }
                    - Không trả markdown, không thêm text ngoài JSON.

                    Tham chiếu từ rule-based:
                    - top_domain: %s (score=%d)
                    - second_domain: %s (score=%d)

                    CV content:
                    %s
                    """.formatted(
                    top.domain().code(),
                    top.score(),
                    second.domain().code(),
                    second.score(),
                    Objects.requireNonNullElse(cvText, "")
            );

            String rawJson =
                    interviewAiClient.generateJson(
                            prompt,
                            AiUseCase.CV_DOMAIN_DETECTION,
                            userId,
                            referenceId
                    );

            DomainClassificationPayload payload =
                    objectMapper.readValue(rawJson, DomainClassificationPayload.class);

            payload.domain = payload.domain == null ? "general" : payload.domain.trim().toLowerCase(Locale.ROOT);
            return payload;
        } catch (Exception ignored) {
            return null;
        }
    }

    private double calculateRuleConfidence(
            int topScore,
            int secondScore
    ) {
        int safeTop = Math.max(0, topScore);
        int safeSecond = Math.max(0, secondScore);

        double baseRatio = safeTop / (double) (safeTop + safeSecond + 1);
        double deltaBoost = Math.min(0.25, (safeTop - safeSecond) * 0.04);
        return clampConfidence(0.35 + (baseRatio * 0.45) + deltaBoost);
    }

    private double clampConfidence(
            Double rawConfidence
    ) {
        if (rawConfidence == null || rawConfidence.isNaN()) {
            return 0.6;
        }

        if (rawConfidence > 1) {
            return 1;
        }

        if (rawConfidence < 0) {
            return 0;
        }

        return Math.round(rawConfidence * 100.0) / 100.0;
    }

    private String normalize(
            String value
    ) {
        if (value == null) {
            return "";
        }

        String withoutAccent =
                Normalizer.normalize(value, Normalizer.Form.NFD)
                        .replaceAll("\\p{M}+", "");

        return withoutAccent
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9+#/&\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private List<String> defaultList(
            List<String> values
    ) {
        return values == null ? List.of() : values;
    }

    private record DomainScore(
            CvDomain domain,
            int score
    ) {
    }

    private static class DomainClassificationPayload {
        public String domain;
        public Double confidence;
        public String reason;
    }
}
