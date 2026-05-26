package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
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

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "from", "have", "has", "will",
            "can", "you", "your", "our", "are", "that", "this", "must",
            "experience", "years", "year", "ability", "skills", "skill",
            "knowledge", "good", "strong", "excellent", "preferred",
            "plus", "required", "requirements", "responsibilities",
            "candidate", "team", "work", "job", "role", "resume", "cv"
    );

    private static final Pattern WORD_PATTERN =
            Pattern.compile("[A-Za-z][A-Za-z0-9+#./-]{1,24}");

    private static final Pattern METRIC_PATTERN =
            Pattern.compile("\\b\\d+(?:[.,]\\d+)?\\s*(%|x|k|m|users?|months?|years?|deals?)\\b");

    @Override
    public KeywordEvaluation evaluate(
            String cvText,
            String jobDescription,
            CvDomainProfile domainProfile
    ) {

        if (jobDescription != null && !jobDescription.isBlank()) {
            return evaluateWithJobDescription(
                    cvText,
                    jobDescription,
                    domainProfile
            );
        }

        return evaluateWithoutJobDescription(
                cvText,
                domainProfile
        );
    }

    private KeywordEvaluation evaluateWithJobDescription(
            String cvText,
            String jobDescription,
            CvDomainProfile domainProfile
    ) {
        String normalizedCv = normalize(cvText);
        List<String> extractedKeywords = extractJobKeywords(jobDescription, domainProfile);

        if (extractedKeywords.isEmpty()) {
            return evaluateWithoutJobDescription(cvText, domainProfile);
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
        int score = scoreByMatchRate(matchRate, domainProfile.getKeywordWeight());

        List<String> notes = new ArrayList<>();
        notes.add("Match từ khóa theo JD: " + matched.size() + "/" + extractedKeywords.size());
        notes.add("Tỷ lệ match: " + Math.round(matchRate * 100) + "%");

        return KeywordEvaluation.builder()
                .score(score)
                .matchRate(matchRate)
                .missingKeywords(missing.stream().limit(12).toList())
                .detectedSkills(matched.stream().limit(20).toList())
                .notes(notes)
                .build();
    }

    private KeywordEvaluation evaluateWithoutJobDescription(
            String cvText,
            CvDomainProfile domainProfile
    ) {
        String normalizedCv = normalize(cvText);
        List<String> keywordLibrary = defaultList(domainProfile.getKeywordLibrary());
        List<String> actionVerbs = defaultList(domainProfile.getActionVerbs());

        List<String> detectedKeywords = new ArrayList<>();
        List<String> missingKeywords = new ArrayList<>();

        for (String keyword : keywordLibrary) {
            String normalizedKeyword = normalize(keyword);
            if (normalizedKeyword.isBlank()) {
                continue;
            }

            if (normalizedCv.contains(normalizedKeyword)) {
                detectedKeywords.add(keyword);
            } else {
                missingKeywords.add(keyword);
            }
        }

        int actionVerbHits = 0;
        for (String actionVerb : actionVerbs) {
            if (normalizedCv.contains(normalize(actionVerb))) {
                actionVerbHits++;
            }
        }

        int metricHits = countMetricHits(cvText);

        double keywordCoverage = keywordLibrary.isEmpty()
                ? 0
                : detectedKeywords.size() / (double) keywordLibrary.size();

        int keywordScore = scoreByCoverage(keywordCoverage, domainProfile.getKeywordWeight());

        List<String> notes = List.of(
                "Không có JD: dùng thư viện từ khóa theo domain " + domainProfile.getDomain().code() + ".",
                "Keyword match: " + detectedKeywords.size() + "/" + keywordLibrary.size(),
                "Action verbs: " + actionVerbHits,
                "Chỉ số định lượng: " + metricHits
        );

        return KeywordEvaluation.builder()
                .score(keywordScore)
                .matchRate(keywordCoverage)
                .missingKeywords(missingKeywords.stream().limit(12).toList())
                .detectedSkills(detectedKeywords.stream().limit(25).toList())
                .notes(notes)
                .build();
    }

    private List<String> extractJobKeywords(
            String jobDescription,
            CvDomainProfile domainProfile
    ) {
        String normalizedJd = normalize(jobDescription);
        LinkedHashSet<String> keywords = new LinkedHashSet<>();

        for (String phrase : defaultList(domainProfile.getKeywordLibrary())) {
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
                if (words.length > 5) {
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
                .limit(35)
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
            double matchRate,
            int maxScore
    ) {
        return scoreByCoverage(matchRate, maxScore);
    }

    private int scoreByCoverage(
            double coverageRate,
            int maxScore
    ) {
        double safeRate = Math.max(0, Math.min(1, coverageRate));
        return (int) Math.round(safeRate * Math.max(0, maxScore));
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

    private <T> List<T> defaultList(
            List<T> values
    ) {
        return values == null ? List.of() : values;
    }
}
