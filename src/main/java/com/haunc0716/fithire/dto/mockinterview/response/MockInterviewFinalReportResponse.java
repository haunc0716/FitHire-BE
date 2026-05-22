package com.haunc0716.fithire.dto.mockinterview.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class MockInterviewFinalReportResponse {

    private Integer overallScore;

    private String summary;

    private List<String> strengths;

    private List<String> weaknesses;

    private List<String> recommendations;
}

