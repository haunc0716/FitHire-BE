package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
import com.haunc0716.fithire.service.cvscoring.model.KeywordEvaluation;
import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class DefaultAtsScoringService
        implements AtsScoringService {

    private static final Pattern METRIC_PATTERN =
            Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(%|x|k|m|users?|requests?|months?|years?|deals?)\\b");

    private static final Set<String> ICON_CHARS = Set.of(
            "\u260E", "\uD83D\uDCDE", "\uD83D\uDCE7", "\uD83D\uDD17", "\uD83C\uDFE2",
            "\uD83D\uDCBC", "\u2705", "\u2714", "\u2B50", "\uD83D\uDD39",
            "\uD83D\uDD38", "\uD83D\uDC49", "\uD83D\uDD25"
    );

    private final KeywordMatchingService keywordMatchingService;

    @Override
    public AtsAnalysisResult analyze(
            ParsedCvData parsedCvData,
            String jobDescription,
            CvDomainProfile domainProfile
    ) {

        boolean hasJobDescription = jobDescription != null && !jobDescription.isBlank();

        int formatScore = calculateFormatScore(parsedCvData, domainProfile.getFormatWeight());

        SectionEvaluation sectionEvaluation =
                calculateSectionScore(parsedCvData, domainProfile.getSectionWeight());

        KeywordEvaluation keywordEvaluation =
                keywordMatchingService.evaluate(
                        parsedCvData.getRawText(),
                        jobDescription,
                        domainProfile
                );

        int keywordScore =
                clampBetween(
                        keywordEvaluation.getScore(),
                        0,
                        domainProfile.getKeywordWeight()
                );

        ContentEvaluation contentEvaluation =
                calculateContentScore(parsedCvData, domainProfile);

        int totalScore = clampScore(
                formatScore +
                        sectionEvaluation.score() +
                        keywordScore +
                        contentEvaluation.score()
        );

        List<String> strengths = buildStrengths(
                parsedCvData,
                formatScore,
                sectionEvaluation.score(),
                keywordScore,
                contentEvaluation.score(),
                domainProfile
        );

        List<String> weaknesses = buildWeaknesses(
                sectionEvaluation.missingSections(),
                keywordEvaluation.getMissingKeywords(),
                contentEvaluation.issues(),
                parsedCvData,
                domainProfile
        );

        List<String> detectedSkills = mergeDetectedSkills(
                parsedCvData.getSkills(),
                keywordEvaluation.getDetectedSkills()
        );

        return AtsAnalysisResult.builder()
                .totalScore(totalScore)
                .formatScore(formatScore)
                .sectionScore(sectionEvaluation.score())
                .keywordScore(keywordScore)
                .contentScore(contentEvaluation.score())
                .missingKeywords(defaultList(keywordEvaluation.getMissingKeywords()))
                .missingSections(sectionEvaluation.missingSections())
                .strengths(strengths)
                .weaknesses(weaknesses)
                .detectedSkills(detectedSkills)
                .contentIssues(contentEvaluation.issues())
                .keywordNotes(defaultList(keywordEvaluation.getNotes()))
                .hasJobDescription(hasJobDescription)
                .build();
    }

    private int calculateFormatScore(
            ParsedCvData parsedCvData,
            int targetWeight
    ) {

        String rawText = Objects.requireNonNullElse(parsedCvData.getRawText(), "");

        int baseScore = 0;

        if (!rawText.isBlank()) {
            baseScore += 5;
        }

        if (!looksTableHeavy(rawText)) {
            baseScore += 5;
        }

        if (!containsUnicodeIcons(rawText)) {
            baseScore += 3;
        }

        if (looksSimpleTypography(rawText)) {
            baseScore += 2;
        }

        if (looksAtsFriendlyLayout(parsedCvData)) {
            baseScore += 5;
        }

        int scaledScore = (int) Math.round((baseScore / 20.0) * targetWeight);
        return clampBetween(scaledScore, 0, targetWeight);
    }

    private SectionEvaluation calculateSectionScore(
            ParsedCvData parsedCvData,
            int targetWeight
    ) {

        int baseScore = 0;
        List<String> missingSections = new ArrayList<>();

        if (hasSection(parsedCvData.getSkills())) {
            baseScore += 5;
        } else {
            missingSections.add("Kỹ năng");
        }

        if (hasSection(parsedCvData.getExperiences())) {
            baseScore += 5;
        } else {
            missingSections.add("Kinh nghiệm");
        }

        if (hasSection(parsedCvData.getEducation())) {
            baseScore += 5;
        } else {
            missingSections.add("Học vấn");
        }

        if (hasSection(parsedCvData.getProjects())) {
            baseScore += 3;
        } else {
            missingSections.add("Dự án");
        }

        if (parsedCvData.isHasSummary()) {
            baseScore += 2;
        } else {
            missingSections.add("Tóm tắt nghề nghiệp");
        }

        int scaledScore = (int) Math.round((baseScore / 20.0) * targetWeight);

        return new SectionEvaluation(
                clampBetween(scaledScore, 0, targetWeight),
                missingSections
        );
    }

    private ContentEvaluation calculateContentScore(
            ParsedCvData parsedCvData,
            CvDomainProfile domainProfile
    ) {
        List<String> achievementLines = new ArrayList<>();
        achievementLines.addAll(defaultList(parsedCvData.getExperiences()));
        achievementLines.addAll(defaultList(parsedCvData.getProjects()));

        int actionVerbHits = 0;
        for (String line : achievementLines) {
            String normalizedLine = normalize(line);
            for (String verb : defaultList(domainProfile.getActionVerbs())) {
                if (normalizedLine.contains(normalize(verb))) {
                    actionVerbHits++;
                    break;
                }
            }
        }

        int metricHits = countMetricHits(parsedCvData.getRawText());

        int domainSignalHits = 0;
        String normalizedRaw = normalize(parsedCvData.getRawText());
        for (String signal : defaultList(domainProfile.getDomainSignals())) {
            String normalizedSignal = normalize(signal);
            if (normalizedSignal.isBlank()) {
                continue;
            }
            if (normalizedRaw.contains(normalizedSignal)) {
                domainSignalHits++;
            }
        }

        double actionQuality = Math.min(1.0, actionVerbHits / 4.0);
        double metricQuality = Math.min(1.0, metricHits / 3.0);
        double signalQuality = Math.min(1.0, domainSignalHits / 4.0);
        double experienceQuality = evaluateExperienceDepth(parsedCvData.getExperiences());

        double totalQuality =
                (actionQuality * 0.28) +
                        (metricQuality * 0.32) +
                        (signalQuality * 0.25) +
                        (experienceQuality * 0.15);

        int score = (int) Math.round(totalQuality * domainProfile.getContentWeight());

        List<String> issues = new ArrayList<>();
        if (actionVerbHits < 2) {
            issues.add("Mô tả kinh nghiệm còn thiếu động từ hành động rõ ràng.");
        }
        if (metricHits == 0) {
            issues.add("Chưa thể hiện thành tựu bằng số liệu/KPI cụ thể.");
        }
        if (domainSignalHits < 2) {
            issues.add("Tín hiệu chuyên môn theo domain " + domainProfile.getDomain().label() + " còn mỏng.");
        }
        if (defaultList(parsedCvData.getExperiences()).size() < 2) {
            issues.add("Phần kinh nghiệm còn ngắn, cần mô tả rõ vai trò và kết quả đạt được.");
        }

        return new ContentEvaluation(
                clampBetween(score, 0, domainProfile.getContentWeight()),
                issues
        );
    }

    private List<String> buildStrengths(
            ParsedCvData parsedCvData,
            int formatScore,
            int sectionScore,
            int keywordScore,
            int contentScore,
            CvDomainProfile domainProfile
    ) {

        List<String> strengths = new ArrayList<>();

        if (formatScore >= Math.round(domainProfile.getFormatWeight() * 0.7f)) {
            strengths.add("Bố cục CV gọn gàng và thân thiện với ATS.");
        }
        if (sectionScore >= Math.round(domainProfile.getSectionWeight() * 0.7f)) {
            strengths.add("Các mục thông tin quan trọng được trình bày khá đầy đủ.");
        }
        if (keywordScore >= Math.round(domainProfile.getKeywordWeight() * 0.7f)) {
            strengths.add("Từ khóa phù hợp với domain " + domainProfile.getDomain().label().toLowerCase(Locale.ROOT) + ".");
        }
        if (contentScore >= Math.round(domainProfile.getContentWeight() * 0.7f)) {
            strengths.add("Kinh nghiệm thể hiện tốt tác động công việc theo đúng ngữ cảnh ngành.");
        }
        if (parsedCvData.isHasEmail() && parsedCvData.isHasPhone()) {
            strengths.add("Thông tin liên hệ rõ ràng và đầy đủ.");
        }

        if (strengths.isEmpty()) {
            strengths.add("CV có nền tảng cơ bản tốt và có thể tối ưu thêm để tăng độ match ATS.");
        }

        return strengths.stream()
                .distinct()
                .limit(6)
                .toList();
    }

    private List<String> buildWeaknesses(
            List<String> missingSections,
            List<String> missingKeywords,
            List<String> contentIssues,
            ParsedCvData parsedCvData,
            CvDomainProfile domainProfile
    ) {

        List<String> weaknesses = new ArrayList<>();

        if (!defaultList(missingSections).isEmpty()) {
            weaknesses.add("Thiếu các mục quan trọng: " + String.join(", ", missingSections) + ".");
        }

        if (!defaultList(missingKeywords).isEmpty()) {
            weaknesses.add("Còn thiếu từ khóa nổi bật cho domain " + domainProfile.getDomain().label().toLowerCase(Locale.ROOT) + ".");
        }

        weaknesses.addAll(defaultList(contentIssues));

        if (!parsedCvData.isHasEmail()) {
            weaknesses.add("Không tìm thấy email trong CV.");
        }
        if (!parsedCvData.isHasPhone()) {
            weaknesses.add("Không tìm thấy số điện thoại trong CV.");
        }

        return weaknesses.stream()
                .distinct()
                .limit(8)
                .toList();
    }

    private List<String> mergeDetectedSkills(
            List<String> parsedSkills,
            List<String> keywordDetectedSkills
    ) {

        LinkedHashSet<String> merged = new LinkedHashSet<>();
        merged.addAll(defaultList(parsedSkills));
        merged.addAll(defaultList(keywordDetectedSkills));

        return merged.stream()
                .filter(skill -> !skill.isBlank())
                .limit(25)
                .toList();
    }

    private boolean looksTableHeavy(
            String text
    ) {

        if (text == null || text.isBlank()) {
            return false;
        }

        long tableIndicators =
                text.chars()
                        .filter(ch -> ch == '|' || ch == '\t')
                        .count();

        double ratio = tableIndicators / (double) Math.max(1, text.length());
        return ratio > 0.012;
    }

    private boolean containsUnicodeIcons(
            String text
    ) {

        if (text == null || text.isBlank()) {
            return false;
        }

        for (String icon : ICON_CHARS) {
            if (text.contains(icon)) {
                return true;
            }
        }

        return false;
    }

    private boolean looksSimpleTypography(
            String text
    ) {

        if (text == null || text.isBlank()) {
            return true;
        }

        int decorativeMarkers = 0;
        String[] markers = {"***", "~~~", "===", ">>>", "<<<"};
        for (String marker : markers) {
            if (text.contains(marker)) {
                decorativeMarkers++;
            }
        }

        return decorativeMarkers <= 1;
    }

    private boolean looksAtsFriendlyLayout(
            ParsedCvData parsedCvData
    ) {

        int presentSections = 0;
        if (hasSection(parsedCvData.getSkills())) {
            presentSections++;
        }
        if (hasSection(parsedCvData.getExperiences())) {
            presentSections++;
        }
        if (hasSection(parsedCvData.getEducation())) {
            presentSections++;
        }
        if (hasSection(parsedCvData.getProjects())) {
            presentSections++;
        }
        if (parsedCvData.isHasSummary()) {
            presentSections++;
        }

        return presentSections >= 3;
    }

    private boolean hasSection(
            List<String> section
    ) {
        return section != null && !section.isEmpty();
    }

    private double evaluateExperienceDepth(
            List<String> experiences
    ) {

        List<String> safeExperiences = defaultList(experiences);

        if (safeExperiences.isEmpty()) {
            return 0.2;
        }

        double avgWords =
                safeExperiences.stream()
                        .mapToInt(line -> line.trim().split("\\s+").length)
                        .average()
                        .orElse(0);

        if (safeExperiences.size() >= 4 && avgWords >= 10) {
            return 1.0;
        }
        if (safeExperiences.size() >= 3 && avgWords >= 8) {
            return 0.8;
        }
        if (safeExperiences.size() >= 2 && avgWords >= 6) {
            return 0.6;
        }
        return 0.4;
    }

    private int countMetricHits(
            String text
    ) {

        Matcher matcher = METRIC_PATTERN.matcher(Objects.requireNonNullElse(text, ""));
        int hits = 0;
        while (matcher.find()) {
            hits++;
        }
        return hits;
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

    private int clampScore(
            int score
    ) {
        return clampBetween(score, 0, 100);
    }

    private int clampBetween(
            int value,
            int min,
            int max
    ) {
        return Math.max(min, Math.min(max, value));
    }

    private <T> List<T> defaultList(
            List<T> items
    ) {
        return items == null ? List.of() : items;
    }

    private record SectionEvaluation(
            int score,
            List<String> missingSections
    ) {
    }

    private record ContentEvaluation(
            int score,
            List<String> issues
    ) {
    }
}
