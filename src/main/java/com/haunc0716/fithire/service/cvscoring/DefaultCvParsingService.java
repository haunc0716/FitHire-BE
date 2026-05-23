package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class DefaultCvParsingService
        implements CvParsingService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("(\\+?\\d[\\d\\s().-]{7,}\\d)");

    private static final List<String> SKILL_KEYWORDS = List.of(
            "java", "spring", "spring boot", "nodejs", "react", "typescript",
            "javascript", "python", "golang", "docker", "kubernetes", "aws",
            "azure", "gcp", "mysql", "postgresql", "mongodb", "redis",
            "rest api", "graphql", "git", "ci/cd", "microservice"
    );

    @Override
    public ParsedCvData parse(
            String cvText
    ) {

        String safeText = Objects.requireNonNullElse(cvText, "");

        List<String> lines =
                Arrays.stream(safeText.split("\\r?\\n"))
                        .map(String::trim)
                        .filter(line -> !line.isBlank())
                        .toList();

        Map<String, List<String>> sectionLines =
                splitIntoSections(lines);

        List<String> skills =
                extractSkills(
                        sectionLines.getOrDefault("skills", List.of()),
                        safeText
                );

        return ParsedCvData.builder()
                .rawText(safeText)
                .skills(skills)
                .experiences(extractSectionItems(sectionLines, "experience"))
                .projects(extractSectionItems(sectionLines, "projects"))
                .education(extractSectionItems(sectionLines, "education"))
                .hasSummary(hasSummary(sectionLines, safeText))
                .hasEmail(EMAIL_PATTERN.matcher(safeText).find())
                .hasPhone(PHONE_PATTERN.matcher(safeText).find())
                .sectionLines(sectionLines)
                .build();
    }

    private Map<String, List<String>> splitIntoSections(
            List<String> lines
    ) {

        Map<String, List<String>> sections = new LinkedHashMap<>();
        sections.put("summary", new ArrayList<>());
        sections.put("skills", new ArrayList<>());
        sections.put("experience", new ArrayList<>());
        sections.put("education", new ArrayList<>());
        sections.put("projects", new ArrayList<>());
        sections.put("certifications", new ArrayList<>());
        sections.put("unknown", new ArrayList<>());

        String currentSection = "unknown";

        for (String line : lines) {
            String detectedSection =
                    detectSectionKey(line);
            if (detectedSection != null) {
                currentSection = detectedSection;
                continue;
            }

            sections.computeIfAbsent(currentSection, key -> new ArrayList<>())
                    .add(line);
        }

        return sections;
    }

    private List<String> extractSectionItems(
            Map<String, List<String>> sections,
            String key
    ) {

        LinkedHashSet<String> items = new LinkedHashSet<>();
        for (String line : sections.getOrDefault(key, List.of())) {
            String cleaned = line.replaceAll("^[\\-*\\u2022]+\\s*", "").trim();
            if (cleaned.length() >= 3) {
                items.add(cleaned);
            }
        }
        return new ArrayList<>(items);
    }

    private List<String> extractSkills(
            List<String> skillSectionLines,
            String rawText
    ) {

        LinkedHashSet<String> extracted = new LinkedHashSet<>();

        for (String line : skillSectionLines) {
            String normalizedLine =
                    line.replace('|', ',');
            String[] tokens =
                    normalizedLine.split("[,;\\u2022/]");
            for (String token : tokens) {
                String skill = token.trim();
                if (skill.length() >= 2 && skill.length() <= 60) {
                    extracted.add(skill);
                }
            }
        }

        String normalizedText = normalize(rawText);
        for (String keyword : SKILL_KEYWORDS) {
            if (normalizedText.contains(normalize(keyword))) {
                extracted.add(keyword);
            }
        }

        return extracted.stream()
                .limit(50)
                .toList();
    }

    private boolean hasSummary(
            Map<String, List<String>> sections,
            String rawText
    ) {

        if (!sections.getOrDefault("summary", List.of()).isEmpty()) {
            return true;
        }

        String normalized = normalize(rawText);
        return normalized.contains("summary") ||
                normalized.contains("objective") ||
                normalized.contains("profile") ||
                normalized.contains("about me") ||
                normalized.contains("tom tat") ||
                normalized.contains("muc tieu nghe nghiep");
    }

    private String detectSectionKey(
            String line
    ) {

        String normalized = normalize(line);

        if (normalized.isBlank() || normalized.length() > 50) {
            return null;
        }

        if (matchesAny(normalized,
                "summary",
                "professional summary",
                "career objective",
                "objective",
                "profile",
                "about me",
                "tom tat",
                "muc tieu nghe nghiep")) {
            return "summary";
        }

        if (matchesAny(normalized,
                "skills",
                "technical skills",
                "core skills",
                "ky nang")) {
            return "skills";
        }

        if (matchesAny(normalized,
                "experience",
                "work experience",
                "employment history",
                "professional experience",
                "kinh nghiem",
                "kinh nghiem lam viec")) {
            return "experience";
        }

        if (matchesAny(normalized,
                "education",
                "hoc van",
                "academic background")) {
            return "education";
        }

        if (matchesAny(normalized,
                "projects",
                "project",
                "du an")) {
            return "projects";
        }

        if (matchesAny(normalized,
                "certifications",
                "certification",
                "chung chi")) {
            return "certifications";
        }

        return null;
    }

    private boolean matchesAny(
            String normalized,
            String... candidates
    ) {

        for (String candidate : candidates) {
            if (normalized.equals(normalize(candidate))) {
                return true;
            }
        }

        return false;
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
                .toLowerCase()
                .replaceAll("[^a-z0-9+#/&\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
