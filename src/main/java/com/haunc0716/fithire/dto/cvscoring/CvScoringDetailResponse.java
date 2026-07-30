package com.haunc0716.fithire.dto.cvscoring;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CvScoringDetailResponse {

    private String criteriaKey;

    private String criteriaName;

    private Integer score;

    private Integer maxScore;

    private String feedback;

    private String suggestion;
}
