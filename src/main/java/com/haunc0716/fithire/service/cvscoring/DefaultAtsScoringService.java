package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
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
            Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(%|x|k|m|users?|requests?|months?|years?)\\b");

    private static final List<String> ACTION_VERBS = List.of(
            "developed", "implemented", "optimized", "designed",
            "built", "led", "improved", "created", "deployed",
            "delivered", "automated", "migrated", "managed"
    );

    private static final List<String> PROJECT_TECH_SIGNALS = List.of(
            "tech stack", "stack", "java", "spring", "react", "node",
            "docker", "kubernetes", "aws", "api", "postgresql", "mysql",
            "redis", "mongodb", "ci/cd", "deployment", "microservice"
    );

    private static final Set<String> ICON_CHARS = Set.of(
            "\u260E", "\uD83D\uDCDE", "\uD83D\uDCE7", "\uD83D\uDD17", "\uD83C\uDFE2",
            "\uD83D\uDCBC", "\u2705", "\u2714", "\u2B50", "\uD83D\uDD39",
            "\uD83D\uDD38", "\uD83D\uDC49", "\uD83D\uDD25"
    );

    private final KeywordMatchingService keywordMatchingService;

    @Override
    public AtsAnalysisResult analyze(
            ParsedCvData parsedCvData,
            String jobDescription
    ) {

        boolean hasJobDescription = jobDescription != null && !jobDescription.isBlank();
        ScoreWeights weights = hasJobDescription
                ? ScoreWeights.withJobDescription()
                : ScoreWeights.withoutJobDescription();

        int formatScore = calculateFormatScore(parsedCvData);

        SectionEvaluation sectionEvaluation =
                calculateSectionScore(parsedCvData, weights.sectionWeight());

        KeywordEvaluation keywordEvaluation =
                keywordMatchingService.evaluate(parsedCvData.getRawText(), jobDescription);

        int keywordScore = hasJobDescription
                ? keywordEvaluation.getScore()
                : Math.min(weights.keywordWeight(), keywordEvaluation.getScore());

        ContentEvaluation contentEvaluation =
                calculateContentScore(parsedCvData, weights.contentWeight());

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
                weights
        );

        List<String> weaknesses = buildWeaknesses(
                sectionEvaluation.missingSections(),
                keywordEvaluation.getMissingKeywords(),
                contentEvaluation.issues(),
                parsedCvData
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
            ParsedCvData parsedCvData
    ) {

        String rawText = Objects.requireNonNullElse(parsedCvData.getRawText(), "");

        int score = 0;

        if (!rawText.isBlank()) {
            score += 5;
        }

        if (!looksTableHeavy(rawText)) {
            score += 5;
        }

        if (!containsUnicodeIcons(rawText)) {
            score += 3;
        }

        if (looksSimpleTypography(rawText)) {
            score += 2;
        }

        if (looksAtsFriendlyLayout(parsedCvData)) {
            score += 5;
        }

        return clampBetween(score, 0, 20);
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
            missingSections.add("Skills");
        }

        if (hasSection(parsedCvData.getExperiences())) {
            baseScore += 5;
        } else {
            missingSections.add("Experience");
        }

        if (hasSection(parsedCvData.getEducation())) {
            baseScore += 5;
        } else {
            missingSections.add("Education");
        }

        if (hasSection(parsedCvData.getProjects())) {
            baseScore += 3;
        } else {
            missingSections.add("Projects");
        }

        if (parsedCvData.isHasSummary()) {
            baseScore += 2;
        } else {
            missingSections.add("Summary");
        }

        int scaledScore = (int) Math.round((baseScore / 20.0) * targetWeight);

        return new SectionEvaluation(
                clampBetween(scaledScore, 0, targetWeight),
                missingSections
        );
    }

    private ContentEvaluation calculateContentScore(
            ParsedCvData parsedCvData,
            int targetWeight
    ) {

        String normalizedText = normalize(parsedCvData.getRawText());

        List<String> achievementLines = new ArrayList<>();
        achievementLines.addAll(defaultList(parsedCvData.getExperiences()));
        achievementLines.addAll(defaultList(parsedCvData.getProjects()));

        int actionVerbHits = 0;
        for (String line : achievementLines) {
            String normalizedLine = normalize(line);
            for (String verb : ACTION_VERBS) {
                if (normalizedLine.contains(normalize(verb))) {
                    actionVerbHits++;
                    break;
                }
            }
        }

        int metricHits = countMetricHits(parsedCvData.getRawText());

        int projectTechHits = 0;
        for (String projectLine : defaultList(parsedCvData.getProjects())) {
            String normalizedProject = normalize(projectLine);
            for (String signal : PROJECT_TECH_SIGNALS) {
                if (normalizedProject.contains(normalize(signal))) {
                    projectTechHits++;
                    break;
                }
            }
        }

        double actionQuality = Math.min(1.0, actionVerbHits / 4.0);
        double metricQuality = Math.min(1.0, metricHits / 3.0);

        double projectQuality;
        if (defaultList(parsedCvData.getProjects()).isEmpty()) {
            projectQuality = 0.35;
        } else {
            projectQuality = Math.min(1.0, projectTechHits / 2.0);
        }

        double experienceQuality = evaluateExperienceDepth(parsedCvData.getExperiences());

        double totalQuality =
                (actionQuality * 0.30) +
                        (metricQuality * 0.25) +
                        (projectQuality * 0.20) +
                        (experienceQuality * 0.25);

        int score = (int) Math.round(totalQuality * targetWeight);

        List<String> issues = new ArrayList<>();
        if (actionVerbHits < 2) {
            issues.add("Bullet points thieu action verbs ro rang.");
        }
        if (metricHits == 0) {
            issues.add("Thieu thanh tuu co so lieu dinh luong.");
        }
        if (defaultList(parsedCvData.getProjects()).isEmpty()) {
            issues.add("Phan Projects con thieu hoac chua du chi tiet.");
        }
        if (defaultList(parsedCvData.getExperiences()).size() < 2) {
            issues.add("Kinh nghiem lam viec mo ta con ngan.");
        }
        if (!normalizedText.contains("github") && !normalizedText.contains("deployment")) {
            issues.add("Nen bo sung tin hieu trien khai thuc te (GitHub/Deployment).");
        }

        return new ContentEvaluation(
                clampBetween(score, 0, targetWeight),
                issues
        );
    }

    private List<String> buildStrengths(
            ParsedCvData parsedCvData,
            int formatScore,
            int sectionScore,
            int keywordScore,
            int contentScore,
            ScoreWeights weights
    ) {

        List<String> strengths = new ArrayList<>();

        if (formatScore >= 16) {
            strengths.add("CV co bo cuc tuong doi ATS-friendly.");
        }
        if (sectionScore >= Math.round(weights.sectionWeight() * 0.7f)) {
            strengths.add("Cac muc quan trong trong CV kha day du.");
        }
        if (keywordScore >= Math.round(weights.keywordWeight() * 0.7f)) {
            strengths.add("Tu khoa ky thuat phu hop voi muc tieu tuyen dung.");
        }
        if (contentScore >= Math.round(weights.contentWeight() * 0.7f)) {
            strengths.add("Noi dung kinh nghiem the hien tot dong gop chuyen mon.");
        }
        if (parsedCvData.isHasEmail() && parsedCvData.isHasPhone()) {
            strengths.add("Thong tin lien he ro rang va day du.");
        }

        if (strengths.isEmpty()) {
            strengths.add("CV co nen tang co ban va co the cai thien them de tang do match ATS.");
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
            ParsedCvData parsedCvData
    ) {

        List<String> weaknesses = new ArrayList<>();

        if (!defaultList(missingSections).isEmpty()) {
            weaknesses.add("Thieu muc quan trong: " + String.join(", ", missingSections));
        }

        if (!defaultList(missingKeywords).isEmpty()) {
            weaknesses.add("Con thieu mot so tu khoa noi bat cho ATS.");
        }

        weaknesses.addAll(defaultList(contentIssues));

        if (!parsedCvData.isHasEmail()) {
            weaknesses.add("Chua tim thay email trong CV.");
        }
        if (!parsedCvData.isHasPhone()) {
            weaknesses.add("Chua tim thay so dien thoai trong CV.");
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

    private record ScoreWeights(
            int formatWeight,
            int sectionWeight,
            int keywordWeight,
            int contentWeight
    ) {
        static ScoreWeights withJobDescription() {
            return new ScoreWeights(20, 20, 35, 25);
        }

        static ScoreWeights withoutJobDescription() {
            return new ScoreWeights(20, 30, 15, 35);
        }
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
