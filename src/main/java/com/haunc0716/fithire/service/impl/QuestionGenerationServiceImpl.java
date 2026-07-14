package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.enums.MockInterviewQuestionSource;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.QuestionGenerationService;
import com.haunc0716.fithire.service.mockinterview.prompt.InterviewPromptTemplateService;
import com.haunc0716.fithire.service.mockinterview.model.GeneratedInterviewQuestion;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class QuestionGenerationServiceImpl
        implements QuestionGenerationService {

    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;
    private final InterviewPromptTemplateService interviewPromptTemplateService;

    @Override
    public GeneratedInterviewQuestion generateNextQuestion(
            MockInterviewSession session,
            int nextOrder,
            List<MockInterviewQuestion> previousQuestions,
            List<MockInterviewAnswer> previousAnswers,
            String followUpHint
    ) {

        String normalizedFollowUp =
                normalizeFollowUp(followUpHint);

        if (normalizedFollowUp != null) {
            return new GeneratedInterviewQuestion(
                    ensureQuestionMark(normalizedFollowUp),
                    "follow_up",
                    MockInterviewQuestionSource.FOLLOW_UP
            );
        }

        return generateByAi(
                session,
                nextOrder,
                previousQuestions,
                previousAnswers
        );
    }

    private GeneratedInterviewQuestion generateByAi(
            MockInterviewSession session,
            int nextOrder,
            List<MockInterviewQuestion> previousQuestions,
            List<MockInterviewAnswer> previousAnswers
    ) {

        String prompt =
                interviewPromptTemplateService
                        .buildQuestionPrompt(
                                session,
                                nextOrder,
                                summarizeQuestions(previousQuestions),
                                summarizeAnswers(previousAnswers)
                        );

        Long userId =
                session.getUser() == null
                        ? null
                        : session.getUser().getId();

        if (userId == null) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không tim thay thông tin user cho session phỏng vấn."
            );
        }

        String raw =
                interviewAiClient.generateJson(
                        prompt,
                        AiUseCase.MOCK_INTERVIEW_QUESTION,
                        userId,
                        session.getId().toString()
                );

        try {
            GeneratedQuestionPayload payload =
                    objectMapper.readValue(
                            raw,
                            GeneratedQuestionPayload.class
                    );

            if (payload.questionText == null ||
                    payload.questionText.isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "NEXAI không trả về câu hỏi hợp lệ."
                );
            }

            return new GeneratedInterviewQuestion(
                    ensureQuestionMark(
                            payload.questionText.trim()
                    ),
                    payload.category == null || payload.category.isBlank()
                            ? "general"
                            : payload.category.trim().toLowerCase(Locale.ROOT),
                    MockInterviewQuestionSource.AI
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Không thể phân tích JSON câu hỏi từ NEXAI."
            );
        }
    }

    private String summarizeQuestions(
            List<MockInterviewQuestion> questions
    ) {

        if (questions == null ||
                questions.isEmpty()) {
            return "";
        }

        return questions
                .stream()
                .skip(Math.max(0, questions.size() - 2L))
                .map(MockInterviewQuestion::getQuestionText)
                .reduce((left, right) -> left + " | " + right)
                .orElse("");
    }

    private String summarizeAnswers(
            List<MockInterviewAnswer> answers
    ) {

        if (answers == null ||
                answers.isEmpty()) {
            return "";
        }

        return answers
                .stream()
                .skip(Math.max(0, answers.size() - 2L))
                .map(MockInterviewAnswer::getAnswerText)
                .map(text -> text.length() > 200
                        ? text.substring(0, 200)
                        : text)
                .reduce((left, right) -> left + " | " + right)
                .orElse("");
    }

    private String normalizeFollowUp(
            String followUpHint
    ) {

        if (followUpHint == null ||
                followUpHint.isBlank()) {
            return null;
        }

        String normalized =
                followUpHint.trim();

        if (normalized.length() < 10) {
            return null;
        }

        if (normalized.length() > 250) {
            return normalized.substring(0, 250);
        }

        return normalized;
    }

    private String ensureQuestionMark(
            String text
    ) {

        if (text.endsWith("?")) {
            return text;
        }

        return text + "?";
    }

    private record GeneratedQuestionPayload(
            String questionText,
            String category
    ) {
    }
}
