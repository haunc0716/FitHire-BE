package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.configuration.AtsV2ScoringProperties;
import com.haunc0716.fithire.service.cvscoring.model.AtsV2ScoreResult;
import com.haunc0716.fithire.service.cvscoring.model.CvJdSemanticAnalysis;
import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AtsV2ScoringService {

    private static final Pattern METRIC_PATTERN =
            Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(?:%|x|k|m|users?|requests?|months?|years?|deals?)(?=\\s|$|[.,;])",
                    Pattern.CASE_INSENSITIVE);

    private static final Map<String, Set<String>> BUILT_IN_ALIASES = builtInAliases();
    private final AtsV2ScoringProperties weights;

    public AtsV2ScoreResult score(
            ParsedCvData parsedCvData,
            CvJdSemanticAnalysis semantic
    ) {
        MatchEvaluation required = match(
                safe(semantic.getRequiredSkills()),
                safe(semantic.getCvSkills()),
                semantic.getSkillAliases()
        );
        MatchEvaluation preferred = match(
                safe(semantic.getPreferredSkills()),
                safe(semantic.getCvSkills()),
                semantic.getSkillAliases()
        );

        double requiredRate = required.rate();
        double preferredRate = preferred.rate();
        int totalRequirementCount = required.total() + preferred.total();
        double keywordRate;
        if (totalRequirementCount == 0) {
            keywordRate = Math.min(0.6, safe(semantic.getCvSkills()).size() / 10.0);
        } else {
            keywordRate = preferred.total() == 0
                    ? requiredRate
                    : (requiredRate * 0.8) + (preferredRate * 0.2);
        }

        validateWeights();
        int keywordScore = scale(keywordRate * 100, weights.getKeyword());
        int experienceScore = scale(semantic.getExperienceMatchPercent(), weights.getExperience());
        int educationScore = scale(semantic.getEducationMatchPercent(), weights.getEducation());
        int projectAchievementScore = scale(
                (percent(semantic.getProjectRelevancePercent()) * 0.7)
                        + (percent(semantic.getAchievementQualityPercent()) * 0.3),
                weights.getProjectAchievement()
        );

        int totalSkillCount = totalRequirementCount;
        int matchedSkillCount = required.matched().size() + preferred.matched().size();
        double coverageRate = totalSkillCount == 0
                ? Math.min(1.0, safe(semantic.getCvSkills()).size() / 8.0)
                : matchedSkillCount / (double) totalSkillCount;
        int skillsCoverageScore = scale(coverageRate * 100, weights.getSkillsCoverage());
        int resumeQualityScore = calculateResumeQuality(parsedCvData);
        int bonusScore = scale(semantic.getBonusMatchPercent(), weights.getBonus());

        List<String> matchedKeywords = merge(required.matched(), preferred.matched(), 40);
        List<String> missingKeywords = merge(required.missing(), preferred.missing(), 30);
        List<String> missingSections = missingSections(parsedCvData);
        List<String> evidence = new ArrayList<>(safe(semantic.getSemanticEvidence()));
        evidence.add("Required keyword coverage: " + Math.round(requiredRate * 100) + "%");
        if (preferred.total() > 0) {
            evidence.add("Preferred keyword coverage: " + Math.round(preferredRate * 100) + "%");
        }

        int total = keywordScore + experienceScore + educationScore
                + projectAchievementScore + skillsCoverageScore
                + resumeQualityScore + bonusScore;

        return AtsV2ScoreResult.builder()
                .totalScore(Math.max(0, Math.min(100, total)))
                .keywordScore(keywordScore)
                .experienceScore(experienceScore)
                .educationScore(educationScore)
                .projectAchievementScore(projectAchievementScore)
                .skillsCoverageScore(skillsCoverageScore)
                .resumeQualityScore(resumeQualityScore)
                .bonusScore(bonusScore)
                .matchedKeywords(matchedKeywords)
                .missingKeywords(missingKeywords)
                .detectedSkills(safe(semantic.getCvSkills()).stream().limit(40).toList())
                .missingSections(missingSections)
                .evidence(evidence.stream().distinct().limit(20).toList())
                .build();
    }

    private MatchEvaluation match(
            List<String> requirements,
            List<String> cvSkills,
            Map<String, List<String>> aiAliases
    ) {
        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        Set<String> normalizedCvSkills = new LinkedHashSet<>();
        for (String skill : cvSkills) {
            normalizedCvSkills.add(normalize(skill));
        }

        for (String requirement : requirements) {
            Set<String> candidates = aliasesFor(requirement, aiAliases);
            boolean found = normalizedCvSkills.stream()
                    .anyMatch(cvSkill -> candidates.stream()
                            .anyMatch(alias -> equivalent(cvSkill, alias)));
            if (found) {
                matched.add(requirement);
            } else {
                missing.add(requirement);
            }
        }
        return new MatchEvaluation(matched, missing, requirements.size());
    }

    private Set<String> aliasesFor(String skill, Map<String, List<String>> aiAliases) {
        LinkedHashSet<String> aliases = new LinkedHashSet<>();
        String normalizedSkill = normalize(skill);
        aliases.add(normalizedSkill);
        aliases.addAll(BUILT_IN_ALIASES.getOrDefault(normalizedSkill, Set.of()));
        if (aiAliases != null) {
            aiAliases.forEach((canonical, values) -> {
                if (equivalent(normalizedSkill, normalize(canonical))) {
                    aliases.add(normalize(canonical));
                    safe(values).forEach(value -> aliases.add(normalize(value)));
                }
            });
        }
        return aliases;
    }

    private boolean equivalent(String left, String right) {
        if (left.isBlank() || right.isBlank()) {
            return false;
        }
        return left.equals(right)
                || (left.length() >= 4 && right.contains(left))
                || (right.length() >= 4 && left.contains(right));
    }

    private int calculateResumeQuality(ParsedCvData cv) {
        double score = 0;
        if (cv.isHasSummary()) score += 1.5;
        if (!safe(cv.getExperiences()).isEmpty()) score += 1.5;
        if (!safe(cv.getProjects()).isEmpty()) score += 1.25;
        if (!safe(cv.getSkills()).isEmpty()) score += 1.25;
        if (!safe(cv.getEducation()).isEmpty()) score += 1.0;
        if (cv.isHasEmail()) score += 0.5;
        if (cv.isHasPhone()) score += 0.5;
        if (METRIC_PATTERN.matcher(Objects.requireNonNullElse(cv.getRawText(), "")).find()) score += 1.0;
        if (looksAtsFriendly(cv)) score += 1.5;
        return scale(score * 10, weights.getResumeQuality());
    }

    private boolean looksAtsFriendly(ParsedCvData cv) {
        String raw = Objects.requireNonNullElse(cv.getRawText(), "");
        long tableMarkers = raw.chars().filter(ch -> ch == '|' || ch == '\t').count();
        return tableMarkers / (double) Math.max(1, raw.length()) <= 0.012
                && safe(cv.getSectionLines()).size() >= 3;
    }

    private List<String> missingSections(ParsedCvData cv) {
        List<String> missing = new ArrayList<>();
        if (!cv.isHasSummary()) missing.add("Tóm tắt nghề nghiệp");
        if (safe(cv.getExperiences()).isEmpty()) missing.add("Kinh nghiệm");
        if (safe(cv.getProjects()).isEmpty()) missing.add("Dự án");
        if (safe(cv.getSkills()).isEmpty()) missing.add("Kỹ năng");
        if (safe(cv.getEducation()).isEmpty()) missing.add("Học vấn");
        return missing;
    }

    private int scale(double percent, int maxScore) {
        return (int) Math.round((Math.max(0, Math.min(100, percent)) / 100.0) * maxScore);
    }

    private void validateWeights() {
        if (weights.total() != 100) {
            throw new IllegalStateException("ATS V2 scoring weights must total 100, but were " + weights.total());
        }
    }

    private int percent(Integer value) {
        return Math.max(0, Math.min(100, value == null ? 0 : value));
    }

    private String normalize(String value) {
        String withoutAccent = Normalizer.normalize(
                Objects.requireNonNullElse(value, ""), Normalizer.Form.NFD
        ).replaceAll("\\p{M}+", "");
        return withoutAccent.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9+#/.\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }

    private <K, V> Map<K, V> safe(Map<K, V> values) {
        return values == null ? Map.of() : values;
    }

    private List<String> merge(List<String> first, List<String> second, int limit) {
        LinkedHashSet<String> merged = new LinkedHashSet<>(safe(first));
        merged.addAll(safe(second));
        return merged.stream().filter(value -> value != null && !value.isBlank()).limit(limit).toList();
    }

    private static Map<String, Set<String>> builtInAliases() {
        Map<String, Set<String>> aliases = new LinkedHashMap<>();
        aliases.put("javascript", Set.of("js"));
        aliases.put("js", Set.of("javascript"));
        aliases.put("typescript", Set.of("ts"));
        aliases.put("node.js", Set.of("nodejs", "node js"));
        aliases.put("nodejs", Set.of("node.js", "node js"));
        aliases.put("rest api", Set.of("restful api", "rest services"));
        aliases.put("postgresql", Set.of("postgres"));
        aliases.put("postgres", Set.of("postgresql"));
        aliases.put("spring boot", Set.of("springboot"));
        aliases.put("microservices", Set.of("microservice"));
        aliases.put("ci/cd", Set.of("continuous integration", "continuous delivery"));
        return Map.copyOf(aliases);
    }

    private record MatchEvaluation(List<String> matched, List<String> missing, int total) {
        double rate() {
            return total == 0 ? 1.0 : matched.size() / (double) total;
        }
    }
}
