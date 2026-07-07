package com.haunc0716.fithire.service;

import com.haunc0716.fithire.service.mockinterview.model.JobDescriptionValidationResult;

public interface JobDescriptionValidationService {

    JobDescriptionValidationResult evaluateForMockInterview(
            Long userId,
            String jd,
            Integer requestedQuestionCount
    );

    JobDescriptionValidationResult validateForMockInterview(
            Long userId,
            String jd,
            Integer requestedQuestionCount
    );
}
