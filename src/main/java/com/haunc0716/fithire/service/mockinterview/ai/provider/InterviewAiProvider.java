package com.haunc0716.fithire.service.mockinterview.ai.provider;

import com.haunc0716.fithire.enums.AiUseCase;

public interface InterviewAiProvider {

    boolean supports(
            String providerCode
    );

    String generateJson(
            String providerCode,
            String prompt,
            AiUseCase useCase,
            Long userId,
            String referenceId
    );

    String providerName(
            String providerCode
    );

    String model();
}
