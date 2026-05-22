package com.haunc0716.fithire.service.cvscoring.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class AtsAnalysisResult {

    private int totalScore;

    private int formatScore;

    private int keywordScore;

    private int contentScore;

    private int sectionScore;

    private List<String> missingKeywords;

    private List<String> missingSections;

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> detectedSkills;

    private List<String> contentIssues;

    private List<String> keywordNotes;

    private boolean hasJobDescription;
}
