package com.haunc0716.fithire.service;

import com.haunc0716.fithire.enums.AiUseCase;

public interface InterviewAiClient {

    String generateJson(
            String prompt,
            AiUseCase useCase,
            Long userId,
            String referenceId
    );

    String provider();

    String model();
}
