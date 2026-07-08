package com.haunc0716.fithire.dto.cvscoring;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class CvScoringLocalizedContentResponse {

    private String languageCode;

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> suggestions;

    private List<String> missingKeywords;

    private List<String> missingSections;

    private List<String> detectedSkills;

    private List<CvScoringDetailResponse> details;
}
