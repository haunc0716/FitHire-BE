package com.haunc0716.fithire.dto.cvscoring;

import lombok.Data;

@Data
public class CvScoringAiDetail {

    private String criteriaKey;

    private String criteriaName;

    private Integer score;

    private String feedback;

    private String suggestion;
}