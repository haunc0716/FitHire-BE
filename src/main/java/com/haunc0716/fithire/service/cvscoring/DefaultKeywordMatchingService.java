package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.KeywordEvaluation;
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
public class DefaultKeywordMatchingService
        implements KeywordMatchingService {

    private static final List<String> KNOWN_TECH_PHRASES = List.of(
            "spring boot", "rest api", "microservices", "microservice",
            "object oriented", "machine learning", "deep learning",
            "react", "vue", "angular", "nodejs", "node.js", "express",
            "next.js", "typescript", "javascript", "java", "python",
            "golang", "c#", ".net", "docker", "kubernetes", "aws",
            "azure", "gcp", "terraform", "jenkins", "gitlab ci",
            "ci/cd", "mysql", "postgresql", "mongodb", "redis",
            "graphql", "rabbitmq", "kafka", "unit test", "testing"
    );

    private static final List<String> GENERIC_TECHNICAL_SIGNALS = List.of(
            "api", "rest", "database", "sql", "git", "testing",
            "deployment", "cloud", "microservice", "ci/cd", "docker",
            "aws", "kubernetes", "backend", "frontend", "security"
    );

    private static final List<String> ACTION_VERBS = List.of(
            "developed", "implemented", "optimized", "designed",
            "built", "led", "improved", "delivered", "managed",
            "created", "architected", "deployed"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "from", "have", "has", "will",
            "can", "you", "your", "our", "are", "that", "this", "must",
            "experience", "years", "year", "ability", "skills", "skill",
            "knowledge", "good", "strong", "excellent", "preferred",
            "plus", "required", "requirements", "responsibilities",
            "candidate", "team", "work", "job", "role"
    );

    private static final Pattern WORD_PATTERN =
            Pattern.compile("[A-Za-z][A-Za-z0-9+#./-]{1,24}");

    private static final Pattern METRIC_PATTERN =
            Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(%|x|k|m|users?|months?|years?)\\b");

    @Override
    public KeywordEvaluation evaluate(
            String cvText,
            String jobDescription
    ) {

        if (jobDescription != null && !jobDescription.isBlank()) {
            return evaluateWithJobDescription(cvText, jobDescription);
        }

        return evaluateWithoutJobDescription(cvText);
    }

    private KeywordEvaluation evaluateWithJobDescription(
            String cvText,
            String jobDescription
    ) {

        String normalizedCv = normalize(cvText);
        List<String> extractedKeywords = extractJobKeywords(jobDescription);

        if (extractedKeywords.isEmpty()) {
            return evaluateWithoutJobDescription(cvText);
        }

        List<String> matched = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        for (String keyword : extractedKeywords) {
            if (normalizedCv.contains(normalize(keyword))) {
                matched.add(keyword);
            } else {
                missing.add(keyword);
            }
        }

        double matchRate = matched.size() / (double) extractedKeywords.size();
        int score = scoreByMatchRate(matchRate);

        List<String> notes = new ArrayList<>();
        notes.add("Match keyword theo JD: " + matched.size() + "/" + extractedKeywords.size());
        notes.add("Ty le match: " + Math.round(matchRate * 100) + "%");

        return KeywordEvaluation.builder()
                .score(score)
                .matchRate(matchRate)
                .missingKeywords(missing.stream().limit(12).toList())
                .detectedSkills(matched.stream().limit(20).toList())
                .notes(notes)
                .build();
    }

    private KeywordEvaluation evaluateWithoutJobDescription(
            String cvText
    ) {

        String normalizedCv = normalize(cvText);
        List<String> detectedTechnical = new ArrayList<>();
        List<String> missingTechnical = new ArrayList<>();

        for (String signal : GENERIC_TECHNICAL_SIGNALS) {
            if (normalizedCv.contains(normalize(signal))) {
                detectedTechnical.add(signal);
            } else {
                missingTechnical.add(signal);
            }
        }

        int actionVerbHits = 0;
        for (String actionVerb : ACTION_VERBS) {
            if (normalizedCv.contains(normalize(actionVerb))) {
                actionVerbHits++;
            }
        }

        int metricHits = countMetricHits(cvText);

        int technicalScore = detectedTechnical.size() >= 4 ? 5 :
                detectedTechnical.isEmpty() ? 0 : 3;
        int actionVerbScore = actionVerbHits >= 4 ? 5 :
                actionVerbHits == 0 ? 0 : 3;
        int metricScore = metricHits >= 2 ? 5 :
                metricHits == 0 ? 0 : 3;

        int score = technicalScore + actionVerbScore + metricScore;
        double matchRate = score / 15.0;

        List<String> notes = List.of(
                "Khong co JD: dung generic professional signal matching.",
                "Technical signals: " + detectedTechnical.size(),
                "Action verbs: " + actionVerbHits,
                "Quantified metrics: " + metricHits
        );

        return KeywordEvaluation.builder()
                .score(score)
                .matchRate(matchRate)
                .missingKeywords(missingTechnical.stream().limit(8).toList())
                .detectedSkills(detectedTechnical.stream().limit(20).toList())
                .notes(notes)
                .build();
    }

    private List<String> extractJobKeywords(
            String jobDescription
    ) {

        String normalizedJd = normalize(jobDescription);
        LinkedHashSet<String> keywords = new LinkedHashSet<>();

        for (String phrase : KNOWN_TECH_PHRASES) {
            if (normalizedJd.contains(normalize(phrase))) {
                keywords.add(phrase);
            }
        }

        String[] chunks = jobDescription.split("[\\r\\n,;|\\u2022]");
        for (String chunk : chunks) {
            String candidate = chunk.trim();
            if (candidate.length() < 2 || candidate.length() > 45) {
                continue;
            }

            String normalizedCandidate = normalize(candidate);
            if (normalizedCandidate.contains(" ")) {
                String[] words = normalizedCandidate.split("\\s+");
                if (words.length > 4) {
                    continue;
                }
            }

            if (!isMostlyStopWords(normalizedCandidate)) {
                keywords.add(candidate);
            }
        }

        Matcher matcher = WORD_PATTERN.matcher(jobDescription);
        while (matcher.find()) {
            String token = matcher.group();
            String normalizedToken = normalize(token);

            if (normalizedToken.length() <= 2 ||
                    STOP_WORDS.contains(normalizedToken)) {
                continue;
            }

            keywords.add(token);
        }

        return keywords.stream()
                .map(String::trim)
                .filter(keyword -> !keyword.isBlank())
                .limit(30)
                .toList();
    }

    private boolean isMostlyStopWords(
            String normalizedCandidate
    ) {

        String[] words = normalizedCandidate.split("\\s+");
        if (words.length == 0) {
            return true;
        }

        int stopWordCount = 0;
        for (String word : words) {
            if (STOP_WORDS.contains(word)) {
                stopWordCount++;
            }
        }

        return stopWordCount >= words.length;
    }

    private int scoreByMatchRate(
            double matchRate
    ) {

        if (matchRate > 0.8) {
            return 35;
        }

        if (matchRate >= 0.6) {
            return 25;
        }

        if (matchRate >= 0.4) {
            return 15;
        }

        return 5;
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
}
