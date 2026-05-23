package com.haunc0716.fithire.dto.cvscoring;

import lombok.Data;

import java.util.List;

@Data
public class CvScoringAiResult {

    private Integer overallScore;

    private List<CvScoringAiDetail> details;

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> improvements;
}