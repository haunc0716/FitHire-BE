package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.enums.MockInterviewQuestionSource;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.QuestionGenerationService;
import com.haunc0716.fithire.service.mockinterview.model.GeneratedInterviewQuestion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class QuestionGenerationServiceImpl
        implements QuestionGenerationService {

    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;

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

        Optional<GeneratedInterviewQuestion> aiQuestion =
                generateByAi(
                        session,
                        nextOrder,
                        previousQuestions,
                        previousAnswers
                );

        if (aiQuestion.isPresent()) {
            return aiQuestion.get();
        }

        return buildFallbackQuestion(
                session,
                nextOrder
        );
    }

    private Optional<GeneratedInterviewQuestion> generateByAi(
            MockInterviewSession session,
            int nextOrder,
            List<MockInterviewQuestion> previousQuestions,
            List<MockInterviewAnswer> previousAnswers
    ) {

        String prompt =
                """
                You are an AI mock interviewer.
                Generate exactly ONE concise interview question.
                Keep the question under 45 words.
                Match candidate context and interview type.
                Return ONLY JSON:
                {
                  "questionText": "",
                  "category": ""
                }

                CONTEXT:
                industry=%s
                level=%s
                interviewType=%s
                questionOrder=%d
                totalQuestions=%d
                jd=%s
                cv=%s
                recentQuestions=%s
                recentAnswers=%s
                """
                        .formatted(
                                session.getIndustry(),
                                session.getLevel(),
                                session.getInterviewType(),
                                nextOrder,
                                session.getTargetQuestionCount(),
                                nullToEmpty(session.getJobDescription()),
                                nullToEmpty(session.getCvContent()),
                                summarizeQuestions(previousQuestions),
                                summarizeAnswers(previousAnswers)
                        );

        Long userId =
                session.getUser() == null
                        ? null
                        : session.getUser().getId();

        if (userId == null) {
            return Optional.empty();
        }

        String raw;
        try {
            raw =
                    interviewAiClient.generateJson(
                            prompt,
                            AiUseCase.MOCK_INTERVIEW_QUESTION,
                            userId,
                            session.getId().toString()
                    );
        } catch (Exception ex) {
            return Optional.empty();
        }

        try {
            GeneratedQuestionPayload payload =
                    objectMapper.readValue(
                            raw,
                            GeneratedQuestionPayload.class
                    );

            if (payload.questionText == null ||
                    payload.questionText.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(
                    new GeneratedInterviewQuestion(
                            ensureQuestionMark(
                                    payload.questionText.trim()
                            ),
                            payload.category == null || payload.category.isBlank()
                                    ? "general"
                                    : payload.category.trim().toLowerCase(Locale.ROOT),
                            MockInterviewQuestionSource.AI
                    )
            );
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private GeneratedInterviewQuestion buildFallbackQuestion(
            MockInterviewSession session,
            int nextOrder
    ) {

        List<FallbackQuestion> questionBank =
                resolveQuestionBank(
                        session.getInterviewType()
                );

        FallbackQuestion chosen =
                questionBank.get(
                        (nextOrder - 1) % questionBank.size()
                );

        String questionText =
                chosen.text();

        if (nextOrder == 1 &&
                session.getIndustry() != null &&
                !session.getIndustry().isBlank()) {
            questionText =
                    "Bạn hãy giới thiệu nhanh kinh nghiệm liên quan đến vị trí "
                            + session.getIndustry().trim()
                            + "?";
        }

        return new GeneratedInterviewQuestion(
                questionText,
                chosen.category(),
                MockInterviewQuestionSource.FALLBACK
        );
    }

    private List<FallbackQuestion> resolveQuestionBank(
            String interviewType
    ) {

        String normalized =
                interviewType == null
                        ? ""
                        : interviewType
                        .trim()
                        .toLowerCase(Locale.ROOT);

        List<FallbackQuestion> technical =
                List.of(
                        new FallbackQuestion("Bạn đã tối ưu hiệu năng một tính năng gần đây như thế nào?", "technical"),
                        new FallbackQuestion("Hãy mô tả quyết định kỹ thuật khó nhất bạn từng đưa ra và trade-off.", "technical"),
                        new FallbackQuestion("Nếu production gặp lỗi nghiêm trọng, bạn sẽ xử lý theo thứ tự nào?", "problem_solving"),
                        new FallbackQuestion("Bạn dùng cách nào để đảm bảo chất lượng code trước khi release?", "technical"),
                        new FallbackQuestion("Bạn đã phối hợp với backend/product để chốt giải pháp ra sao?", "collaboration")
                );

        List<FallbackQuestion> behavioral =
                List.of(
                        new FallbackQuestion("Hãy kể một lần bạn xử lý xung đột trong team theo mô hình STAR.", "behavioral"),
                        new FallbackQuestion("Bạn ưu tiên công việc khi có nhiều deadline cùng lúc như thế nào?", "behavioral"),
                        new FallbackQuestion("Bạn đã từng nhận feedback khó nghe và cải thiện ra sao?", "behavioral"),
                        new FallbackQuestion("Bạn làm gì để giữ tinh thần chủ động khi dự án bị chậm tiến độ?", "behavioral"),
                        new FallbackQuestion("Hãy kể một tình huống bạn tạo ảnh hưởng tích cực lên team.", "culture")
                );

        List<FallbackQuestion> mixed =
                new ArrayList<>();
        mixed.addAll(technical);
        mixed.addAll(behavioral);

        if (normalized.contains("tech") ||
                normalized.contains("technical") ||
                normalized.contains("coding")) {
            return technical;
        }

        if (normalized.contains("behavior") ||
                normalized.contains("hr") ||
                normalized.contains("culture")) {
            return behavioral;
        }

        return mixed;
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

    private String nullToEmpty(
            String value
    ) {

        return value == null ? "" : value;
    }

    private record GeneratedQuestionPayload(
            String questionText,
            String category
    ) {
    }

    private record FallbackQuestion(
            String text,
            String category
    ) {
    }
}
