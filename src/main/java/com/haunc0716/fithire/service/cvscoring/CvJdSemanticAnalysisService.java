package com.haunc0716.fithire.service.cvscoring;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.service.CvAiClient;
import com.haunc0716.fithire.service.cvscoring.model.CvJdSemanticAnalysis;
import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
@Slf4j
@RequiredArgsConstructor
public class CvJdSemanticAnalysisService {

    private static final Pattern JD_TOKEN_PATTERN =
            Pattern.compile("[\\p{L}][\\p{L}\\p{N}+#./-]{1,30}");

    private static final List<String> JD_STOP_WORDS = List.of(
            "and", "the", "for", "with", "from", "this", "that", "you", "your",
            "experience", "skill", "skills", "required", "preferred", "job", "role",
            "và", "các", "cho", "với", "kinh", "nghiệm", "kỹ", "năng", "yêu", "cầu"
    );

    private final CvAiClient cvAiClient;
    private final ObjectMapper objectMapper;

    public CvJdSemanticAnalysis analyze(
            String cvText,
            String jobDescription,
            ParsedCvData parsedCvData,
            Long userId,
            String referenceId
    ) {
        try {
            String rawJson = cvAiClient.generateJson(
                    buildPrompt(cvText, jobDescription),
                    AiUseCase.CV_SCORING,
                    userId,
                    referenceId + "::v2-semantic"
            );
            return normalize(
                    objectMapper.readValue(rawJson, CvJdSemanticAnalysis.class),
                    parsedCvData,
                    jobDescription
            );
        } catch (Exception exception) {
            log.warn("CV scoring V2 semantic analysis fallback for referenceId={}: {}",
                    referenceId, exception.getMessage());
            return fallback(jobDescription, parsedCvData);
        }
    }

    private String buildPrompt(String cvText, String jobDescription) {
        return """
                You are an ATS semantic extraction engine. Analyze the CV and job description.
                Do not calculate any weighted or final score. Return ONLY valid JSON using this schema:
                {
                  "requiredSkills": ["canonical skill"],
                  "preferredSkills": ["canonical skill"],
                  "cvSkills": ["canonical skill"],
                  "skillAliases": {"canonical skill": ["alias", "Vietnamese/English equivalent"]},
                  "requiredExperienceYears": 0,
                  "candidateExperienceYears": 0,
                  "experienceMatchPercent": 0,
                  "educationMatchPercent": 0,
                  "projectRelevancePercent": 0,
                  "achievementQualityPercent": 0,
                  "bonusMatchPercent": 0,
                  "experiences": ["short extracted fact"],
                  "education": ["short extracted fact"],
                  "projects": ["short extracted fact"],
                  "achievements": ["quantified achievement"],
                  "certificates": ["certificate"],
                  "languages": ["language"],
                  "semanticEvidence": ["short factual reason"]
                }

                Rules:
                - Percent fields must be integers from 0 to 100 and are semantic evidence inputs, not scores.
                - Normalize equivalent Vietnamese/English technical terms to the same canonical skill.
                - requiredSkills contains explicit must-have requirements only.
                - preferredSkills contains nice-to-have skills, certificates, and technologies.
                - Do not invent experience, education, projects, certificates, or achievements.
                - If the job description is empty, infer only a conservative generic profile from the CV domain.

                JOB DESCRIPTION:
                %s

                CV:
                %s
                """.formatted(
                truncate(Objects.requireNonNullElse(jobDescription, ""), 12000),
                truncate(Objects.requireNonNullElse(cvText, ""), 30000)
        );
    }

    private CvJdSemanticAnalysis normalize(
            CvJdSemanticAnalysis value,
            ParsedCvData parsedCvData,
            String jobDescription
    ) {
        if (value == null) {
            return fallback(jobDescription, parsedCvData);
        }
        value.setRequiredSkills(clean(value.getRequiredSkills(), 40));
        value.setPreferredSkills(clean(value.getPreferredSkills(), 30));
        value.setCvSkills(merge(clean(value.getCvSkills(), 50), parsedCvData.getSkills(), 50));
        value.setSkillAliases(value.getSkillAliases() == null ? Map.of() : value.getSkillAliases());
        value.setExperiences(merge(value.getExperiences(), parsedCvData.getExperiences(), 30));
        value.setEducation(merge(value.getEducation(), parsedCvData.getEducation(), 15));
        value.setProjects(merge(value.getProjects(), parsedCvData.getProjects(), 25));
        value.setAchievements(clean(value.getAchievements(), 20));
        value.setCertificates(clean(value.getCertificates(), 20));
        value.setLanguages(clean(value.getLanguages(), 15));
        value.setSemanticEvidence(clean(value.getSemanticEvidence(), 20));
        value.setExperienceMatchPercent(percent(value.getExperienceMatchPercent()));
        value.setEducationMatchPercent(percent(value.getEducationMatchPercent()));
        value.setProjectRelevancePercent(percent(value.getProjectRelevancePercent()));
        value.setAchievementQualityPercent(percent(value.getAchievementQualityPercent()));
        value.setBonusMatchPercent(percent(value.getBonusMatchPercent()));
        return value;
    }

    private CvJdSemanticAnalysis fallback(String jobDescription, ParsedCvData parsedCvData) {
        List<String> required = extractFallbackKeywords(jobDescription);
        int experiencePercent = parsedCvData.getExperiences().isEmpty() ? 20 : 55;
        int educationPercent = parsedCvData.getEducation().isEmpty() ? 20 : 60;
        int projectPercent = parsedCvData.getProjects().isEmpty() ? 15 : 55;
        return CvJdSemanticAnalysis.builder()
                .requiredSkills(required)
                .preferredSkills(List.of())
                .cvSkills(clean(parsedCvData.getSkills(), 50))
                .skillAliases(Map.of())
                .experienceMatchPercent(experiencePercent)
                .educationMatchPercent(educationPercent)
                .projectRelevancePercent(projectPercent)
                .achievementQualityPercent(containsMetric(parsedCvData.getRawText()) ? 65 : 25)
                .bonusMatchPercent(0)
                .experiences(clean(parsedCvData.getExperiences(), 30))
                .education(clean(parsedCvData.getEducation(), 15))
                .projects(clean(parsedCvData.getProjects(), 25))
                .achievements(List.of())
                .certificates(List.of())
                .languages(List.of())
                .semanticEvidence(List.of("AI semantic extraction was unavailable; deterministic fallback was used."))
                .build();
    }

    private List<String> extractFallbackKeywords(String jobDescription) {
        LinkedHashSet<String> values = new LinkedHashSet<>();
        var matcher = JD_TOKEN_PATTERN.matcher(Objects.requireNonNullElse(jobDescription, ""));
        while (matcher.find() && values.size() < 30) {
            String token = matcher.group().trim();
            String normalized = token.toLowerCase(Locale.ROOT);
            if (token.length() > 2 && !JD_STOP_WORDS.contains(normalized)) {
                values.add(token);
            }
        }
        return List.copyOf(values);
    }

    private boolean containsMetric(String text) {
        return Objects.requireNonNullElse(text, "").matches("(?s).*\\d+(?:[.,]\\d+)?\\s*(?:%|x|k|m).*");
    }

    private List<String> merge(List<String> first, List<String> second, int limit) {
        LinkedHashSet<String> merged = new LinkedHashSet<>(clean(first, limit));
        merged.addAll(clean(second, limit));
        return merged.stream().limit(limit).toList();
    }

    private List<String> clean(List<String> values, int limit) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .distinct()
                .limit(limit)
                .toList();
    }

    private int percent(Integer value) {
        return Math.max(0, Math.min(100, value == null ? 0 : value));
    }

    private String truncate(String value, int maxLength) {
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
