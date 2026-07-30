package com.haunc0716.fithire.service.cvscoring.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class AtsV2ScoreResult {

    public static final int SCORING_VERSION = 2;

    private int totalScore;
    private int keywordScore;
    private int experienceScore;
    private int educationScore;
    private int projectAchievementScore;
    private int skillsCoverageScore;
    private int resumeQualityScore;
    private int bonusScore;

    private List<String> matchedKeywords;
    private List<String> missingKeywords;
    private List<String> detectedSkills;
    private List<String> missingSections;
    private List<String> evidence;
}
