package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.configuration.InterviewAiProperties;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.mockinterview.ai.provider.InterviewAiProvider;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InterviewAiClientRouter implements InterviewAiClient {

    private final InterviewAiProperties interviewAiProperties;
    private final List<InterviewAiProvider> providers;

    @Override
    public String generateJson(
            String prompt,
            AiUseCase useCase,
            Long userId,
            String referenceId
    ) {

        String providerCode =
                resolveProviderCode();

        InterviewAiProvider provider =
                resolveProvider(providerCode);

        return provider.generateJson(
                providerCode,
                prompt,
                useCase,
                userId,
                referenceId
        );
    }

    @Override
    public String provider() {
        String providerCode =
                resolveProviderCode();

        return resolveProvider(providerCode)
                .providerName(providerCode);
    }

    @Override
    public String model() {
        String providerCode =
                resolveProviderCode();

        return resolveProvider(providerCode)
                .model();
    }

    private InterviewAiProvider resolveProvider(
            String providerCode
    ) {

        return providers.stream()
                .filter(provider ->
                        provider.supports(providerCode)
                )
                .findFirst()
                .orElseThrow(() ->
                        new ApiException(
                                HttpStatus.INTERNAL_SERVER_ERROR,
                                "Không tim thay AI provider phu hop: " + providerCode
                        )
                );
    }

    private String resolveProviderCode() {
        String provider =
                interviewAiProperties.getProvider();

        if (provider == null ||
                provider.isBlank()) {
            return "nexai";
        }

        return provider.trim()
                .toLowerCase(Locale.ROOT);
    }
}
