package com.haunc0716.fithire.service.cvscoring.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class KeywordEvaluation {

    private int score;

    private double matchRate;

    private List<String> missingKeywords;

    private List<String> detectedSkills;

    private List<String> notes;
}
