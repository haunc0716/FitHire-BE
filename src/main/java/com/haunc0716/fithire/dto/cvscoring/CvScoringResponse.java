package com.haunc0716.fithire.dto.cvscoring;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
@Builder
public class CvScoringResponse {

    private UUID sessionId;

    private Integer overallScore;

    private List<CvScoringDetailResponse> details;

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> improvements;
}