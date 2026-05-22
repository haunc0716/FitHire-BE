package com.haunc0716.fithire.dto.cvscoring;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CvScoringDetailResponse {

    private String criteriaKey;

    private String criteriaName;

    private Integer score;

    private String feedback;

    private String suggestion;
}