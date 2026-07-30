package com.haunc0716.fithire.dto.cvscoring;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class CvScoringResponse {

    private UUID sessionId;

    private Integer totalScore;

    private Integer overallScore;

    private Integer scoringVersion;

    private Integer formatScore;

    private Integer keywordScore;

    private Integer contentScore;

    private Integer sectionScore;

    private Integer experienceScore;

    private Integer educationScore;

    private Integer projectAchievementScore;

    private Integer skillsCoverageScore;

    private Integer resumeQualityScore;

    private Integer bonusScore;

    private String detectedDomain;

    private String detectedLanguage;

    private Double domainConfidence;

    private String appliedRubric;

    private List<String> missingKeywords;

    private List<String> matchedKeywords;

    private List<String> missingSections;

    private List<String> detectedSkills;

    private List<CvScoringDetailResponse> details;

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> suggestions;

    // ATS V2 name; suggestions remains for backward compatibility.
    private List<String> recommendations;

    // Backward-compatible alias for previous frontend.
    private List<String> improvements;

    private CvScoringLocalizedContentResponse localizedContent;
}
