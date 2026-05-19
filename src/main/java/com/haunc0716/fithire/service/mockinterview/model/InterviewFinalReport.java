package com.haunc0716.fithire.service.mockinterview.model;

import java.util.List;

public record InterviewFinalReport(
        Integer overallScore,
        String summary,
        List<String> strengths,
        List<String> weaknesses,
        List<String> recommendations
) {
}

