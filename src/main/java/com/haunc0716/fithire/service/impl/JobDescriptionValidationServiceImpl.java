package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.JobDescriptionValidationService;
import com.haunc0716.fithire.service.mockinterview.model.JobDescriptionValidationResult;
import com.haunc0716.fithire.service.mockinterview.prompt.InterviewPromptTemplateService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JobDescriptionValidationServiceImpl implements JobDescriptionValidationService {

    private static final int DEFAULT_QUESTION_COUNT = 5;
    private static final int MIN_REQUIRED_QUESTION_COUNT = 4;
    private static final int MIN_JD_LENGTH = 10;
    private static final int MAX_JD_LENGTH = 5000;
    private static final int MIN_READINESS_SCORE = 70;

    private final InterviewAiClient interviewAiClient;
    private final InterviewPromptTemplateService interviewPromptTemplateService;
    private final ObjectMapper objectMapper;

    @Override
    public JobDescriptionValidationResult evaluateForMockInterview(
            Long userId,
            String jd,
            Integer requestedQuestionCount
    ) {

        String normalizedJd =
                normalizeBasicJd(jd, false);

        if (normalizedJd == null) {
            return invalidResult(
                    "JD chua du thong tin de tao buoi phong van mo phong.",
                    "Vui long nhap them thong tin ve cong viec, role, ky nang, cong nghe hoac yeu cau tuyen dung.",
                    List.of("context")
            );
        }

        int requiredQuestionCount =
                resolveRequiredQuestionCount(requestedQuestionCount);

        String prompt =
                interviewPromptTemplateService
                        .buildJdValidationPrompt(
                                normalizedJd,
                                requiredQuestionCount
                        );

        String raw =
                interviewAiClient.generateJson(
                        prompt,
                        AiUseCase.MOCK_INTERVIEW_JD_VALIDATION,
                        userId,
                        "mock-interview-jd-validation"
                );

        return parseResult(raw);
    }

    @Override
    public JobDescriptionValidationResult validateForMockInterview(
            Long userId,
            String jd,
            Integer requestedQuestionCount
    ) {

        JobDescriptionValidationResult result =
                evaluateForMockInterview(
                        userId,
                        jd,
                        requestedQuestionCount
                );

        if (!isValidForQuestionGeneration(result)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    buildInvalidJdMessage(result)
            );
        }

        return result;
    }

    private String normalizeBasicJd(
            String jd,
            boolean throwOnInvalid
    ) {

        if (jd == null || jd.isBlank()) {
            if (throwOnInvalid) {
                throw invalidJdException(
                        "JD la bat buoc de tao buoi phong van mo phong."
                );
            }
            return null;
        }

        String normalized =
                jd.trim();

        if (normalized.length() < MIN_JD_LENGTH) {
            if (throwOnInvalid) {
                throw invalidJdException(
                        "JD qua ngan de tao buoi phong van mo phong. Vui long nhap them thong tin ve cong viec hoac yeu cau tuyen dung."
                );
            }
            return null;
        }

        if (normalized.length() > MAX_JD_LENGTH) {
            throw invalidJdException(
                    "JD qua dai. Vui long rut gon JD duoi " + MAX_JD_LENGTH + " ky tu va giu lai cac thong tin quan trong."
            );
        }

        return normalized;
    }

    private int resolveRequiredQuestionCount(
            Integer requestedQuestionCount
    ) {

        int resolved =
                requestedQuestionCount == null
                        ? DEFAULT_QUESTION_COUNT
                        : requestedQuestionCount;

        return Math.max(MIN_REQUIRED_QUESTION_COUNT, resolved);
    }

    private JobDescriptionValidationResult parseResult(
            String raw
    ) {

        try {
            return objectMapper.readValue(
                    raw,
                    JobDescriptionValidationResult.class
            );
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Khong the phan tich JSON validate JD tu NEXAI."
            );
        }
    }

    private boolean isValidForQuestionGeneration(
            JobDescriptionValidationResult result
    ) {

        if (result == null) {
            return false;
        }

        return result.valid()
                && result.questionReadinessScore() >= MIN_READINESS_SCORE
                && result.canGenerateSpecificQuestions();
    }

    private JobDescriptionValidationResult invalidResult(
            String reason,
            String suggestedFix,
            List<String> missingFields
    ) {

        return new JobDescriptionValidationResult(
                false,
                0,
                "",
                "",
                List.of(),
                List.of(),
                List.of(),
                false,
                0,
                missingFields == null ? List.of() : missingFields,
                reason,
                suggestedFix
        );
    }

    private String buildInvalidJdMessage(
            JobDescriptionValidationResult result
    ) {

        String defaultMessage =
                "JD chua du thong tin de tao buoi phong van. Vui long bo sung them ngu canh ve cong viec, ky nang, cong nghe hoac yeu cau tuyen dung.";

        if (result == null) {
            return defaultMessage;
        }

        String suggestedFix =
                trimToNull(result.suggestedFix());

        if (suggestedFix != null) {
            return suggestedFix;
        }

        String reason =
                trimToNull(result.reason());

        if (reason != null) {
            return reason;
        }

        List<String> missingFields =
                result.missingFields();

        if (missingFields != null && !missingFields.isEmpty()) {
            return defaultMessage + " Dang thieu: " + String.join(", ", missingFields) + ".";
        }

        return defaultMessage;
    }

    private ApiException invalidJdException(
            String message
    ) {

        return new ApiException(
                HttpStatus.BAD_REQUEST,
                message
        );
    }

    private String trimToNull(
            String value
    ) {

        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}
