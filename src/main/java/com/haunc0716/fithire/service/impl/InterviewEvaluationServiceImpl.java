package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.InterviewEvaluationService;
import com.haunc0716.fithire.service.mockinterview.model.InterviewAnswerEvaluation;
import com.haunc0716.fithire.service.mockinterview.model.InterviewFinalReport;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;
import com.haunc0716.fithire.service.mockinterview.prompt.InterviewPromptTemplateService;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class InterviewEvaluationServiceImpl
        implements InterviewEvaluationService {

    private static final List<String> UNCERTAIN_ANSWER_MARKERS = List.of(
            "khong biet",
            "không biết",
            "chua biet",
            "chưa biết",
            "toi khong biet",
            "tôi không biết",
            "em khong biet",
            "em không biết",
            "chua tung nghe",
            "chưa từng nghe",
            "chua ro",
            "chưa rõ"
    );

    private static final List<String> LENGTH_PRESSURE_MARKERS = List.of(
            "quá ngắn",
            "qua ngan",
            "quá dài",
            "qua dai",
            "thiếu thông tin",
            "thieu thong tin",
            "thiếu thông tin cần thiết",
            "thieu thong tin can thiet",
            "thiếu thông tin cần thiết để đánh giá năng lực",
            "thieu thong tin can thiet de danh gia nang luc",
            "đánh giá năng lực",
            "danh gia nang luc",
            "không cung cấp thông tin gì",
            "khong cung cap thong tin gi",
            "không cung cấp thông tin nào",
            "khong cung cap thong tin nao",
            "không cung cấp thông tin cần thiết",
            "khong cung cap thong tin can thiet",
            "bạn cần bổ sung kiến thức",
            "ban can bo sung kien thuc",
            "bạn nên tìm hiểu thêm",
            "ban nen tim hieu them",
            "bạn nên chia sẻ ít nhất",
            "ban nen chia se it nhat",
            "bạn có thể bổ sung thêm",
            "ban co the bo sung them"
    );

    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;
    private final InterviewPromptTemplateService interviewPromptTemplateService;

    @Override
    public InterviewAnswerEvaluation evaluateAnswer(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer,
            List<MockInterviewAnswer> previousAnswers
    ) {

        return evaluateByAi(
                session,
                question,
                processedAnswer,
                previousAnswers
        );
    }

    @Override
    public InterviewFinalReport buildFinalReport(
            MockInterviewSession session,
            List<MockInterviewQuestion> questions,
            List<MockInterviewAnswer> answers
    ) {

        return buildReportByAi(
                session,
                questions,
                answers
        );
    }

    private InterviewAnswerEvaluation evaluateByAi(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer,
            List<MockInterviewAnswer> previousAnswers
    ) {

        String prompt =
                interviewPromptTemplateService
                        .buildAnswerEvaluationPrompt(
                                session,
                                question.getQuestionText(),
                                processedAnswer,
                                previousAnswers == null ? 0 : previousAnswers.size()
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
                        AiUseCase.MOCK_INTERVIEW_EVALUATION,
                        userId,
                        session.getId().toString()
                );

        try {
            AiEvaluationPayload payload =
                    objectMapper.readValue(
                            raw,
                            AiEvaluationPayload.class
                    );

            if (payload.feedback == null ||
                    payload.feedback.isBlank()) {
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "NEXAI không trả về feedback hop le cho câu trả lời."
                );
            }

            return adaptEvaluation(
                    processedAnswer,
                    new InterviewAnswerEvaluation(
                            clampScore(payload.contentScore),
                            clampScore(payload.communicationScore),
                            clampScore(payload.technicalScore),
                            clampScore(payload.overallScore),
                            sanitizeFeedback(processedAnswer, payload.feedback),
                            sanitizeFollowUp(processedAnswer, payload.followUpQuestion)
                    )
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Không the phân tích JSON danh gia tu NEXAI."
            );
        }
    }

    private InterviewFinalReport buildReportByAi(
            MockInterviewSession session,
            List<MockInterviewQuestion> questions,
            List<MockInterviewAnswer> answers
    ) {

        if (answers == null || answers.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Không thể tạo báo cáo khi chưa có câu trả lời."
            );
        }

        String qaSummary =
                buildQaSummary(questions, answers);

        String prompt =
                interviewPromptTemplateService
                        .buildFinalReportPrompt(
                                session,
                                questions == null ? 0 : questions.size(),
                                answers.size(),
                                qaSummary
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
                        AiUseCase.MOCK_INTERVIEW_FINAL_REPORT,
                        userId,
                        session.getId().toString()
                );

        try {
            AiFinalReportPayload payload =
                    objectMapper.readValue(
                            raw,
                            AiFinalReportPayload.class
                    );

            List<String> strengths =
                    normalizeList(payload.strengths);
            List<String> weaknesses =
                    normalizeList(payload.weaknesses);
            List<String> recommendations =
                    normalizeList(payload.recommendations);

            if (payload.summary == null ||
                    payload.summary.isBlank() ||
                    strengths.isEmpty() ||
                    weaknesses.isEmpty() ||
                    recommendations.isEmpty()) {
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY,
                        "NEXAI không trả về bao cao tổng kết hop le."
                );
            }

            return new InterviewFinalReport(
                    clampScore(payload.overallScore),
                    payload.summary.trim(),
                    strengths,
                    weaknesses,
                    recommendations
            );
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "Không the phân tích JSON bao cao tu NEXAI."
            );
        }
    }

    private String buildQaSummary(
            List<MockInterviewQuestion> questions,
            List<MockInterviewAnswer> answers
    ) {

        if (questions == null || questions.isEmpty()) {
            return "";
        }

        Map<UUID, MockInterviewAnswer> byQuestionId =
                answers.stream()
                        .collect(Collectors.toMap(
                                answer -> answer.getQuestion().getId(),
                                answer -> answer,
                                (left, right) -> right
                        ));

        StringBuilder builder =
                new StringBuilder();

        for (MockInterviewQuestion question : questions) {
            MockInterviewAnswer answer =
                    byQuestionId.get(question.getId());

            if (answer == null) {
                continue;
            }

            builder.append("Q:")
                    .append(question.getQuestionText())
                    .append(" | A:")
                    .append(shorten(answer.getAnswerText(), 220))
                    .append(" | Score:")
                    .append(answer.getOverallScore())
                    .append(" || ");
        }

        return shorten(builder.toString(), 4000);
    }

    private List<String> normalizeList(
            List<String> values
    ) {

        if (values == null || values.isEmpty()) {
            return List.of();
        }

        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .distinct()
                .limit(5)
                .toList();
    }

    private int clampScore(
            Integer score
    ) {

        if (score == null) {
            return 0;
        }

        return Math.max(0, Math.min(100, score));
    }

    private InterviewAnswerEvaluation adaptEvaluation(
            ProcessedInterviewAnswer processedAnswer,
            InterviewAnswerEvaluation evaluation
    ) {

        String answerText =
                processedAnswer == null || processedAnswer.answerText() == null
                        ? ""
                        : processedAnswer.answerText().trim();

        if (!isUserAdmittingLackOfKnowledge(answerText)) {
            return evaluation;
        }

        int contentScore = Math.min(evaluation.contentScore(), 35);
        int communicationScore = Math.max(evaluation.communicationScore(), 35);
        int technicalScore = Math.min(evaluation.technicalScore(), 25);
        int overallScore = Math.min(evaluation.overallScore(), 35);

        String feedback =
                "Bạn trả lời trung thực là chưa biết, điều này ổn. Để tốt hơn, bạn có thể nói thêm bạn chưa rõ phần nào hoặc cách bạn sẽ tìm hiểu nhanh sau buổi phỏng vấn.";

        String followUpQuestion =
                "Nếu chưa rõ khái niệm này, bạn sẽ bắt đầu tìm hiểu nó như thế nào?";

        return new InterviewAnswerEvaluation(
                contentScore,
                communicationScore,
                technicalScore,
                overallScore,
                feedback,
                followUpQuestion
        );
    }

    private boolean isUserAdmittingLackOfKnowledge(
            String answerText
    ) {

        if (answerText == null || answerText.isBlank()) {
            return false;
        }

        String normalized =
                answerText.toLowerCase();

        return UNCERTAIN_ANSWER_MARKERS.stream()
                .anyMatch(normalized::contains);
    }

    private String sanitizeFollowUp(
            ProcessedInterviewAnswer processedAnswer,
            String value
    ) {

        String answerText =
                processedAnswer == null || processedAnswer.answerText() == null
                        ? ""
                        : processedAnswer.answerText().trim();

        if (containsLengthPressure(value)) {
            if (isUserAdmittingLackOfKnowledge(answerText)) {
                return "Nếu chưa rõ phần này, bạn sẽ bắt đầu tìm hiểu từ đâu hoặc hỏi ai để nắm nhanh hơn?";
            }
            return "Bạn có thể chia sẻ thêm một ý hoặc ví dụ cụ thể liên quan đến câu trả lời vừa rồi không?";
        }

        if (value == null || value.isBlank()) {
            return "Ban co the chia se them mot vi du cu the lien quan den câu trả lời vua roi không?";
        }

        String normalized =
                value.trim();

        if (!normalized.endsWith("?")) {
            return normalized + "?";
        }

        return normalized;
    }

    private String sanitizeFeedback(
            ProcessedInterviewAnswer processedAnswer,
            String value
    ) {

        String answerText =
                processedAnswer == null || processedAnswer.answerText() == null
                        ? ""
                        : processedAnswer.answerText().trim();

        if (value == null || value.isBlank()) {
            if (isUserAdmittingLackOfKnowledge(answerText)) {
                return "Bạn trả lời trung thực là chưa rõ, điều này vẫn ổn. Lần sau bạn có thể nói thêm phần nào bạn chưa nắm và cách bạn sẽ tìm hiểu để thể hiện tinh thần học hỏi.";
            }
            return "Câu trả lời của bạn có liên quan đến câu hỏi. Nếu bổ sung thêm một ý chính hoặc ví dụ ngắn, bạn sẽ thể hiện rõ cách nghĩ của mình hơn.";
        }

        String normalized = value.trim();
        if (!containsLengthPressure(normalized)) {
            return normalized;
        }

        if (isUserAdmittingLackOfKnowledge(answerText)) {
            return "Bạn đã trả lời thẳng thắn là chưa biết, điều này hoàn toàn chấp nhận được. Để tạo ấn tượng tốt hơn, bạn có thể nói rõ phần mình chưa nắm và cách bạn dự định học thêm sau buổi phỏng vấn.";
        }

        return "Câu trả lời của bạn đã bám vào câu hỏi. Nếu bổ sung thêm một ý cụ thể hoặc ví dụ ngắn, nhà tuyển dụng sẽ dễ thấy rõ hơn cách bạn hiểu và xử lý vấn đề.";
    }

    private boolean containsLengthPressure(
            String value
    ) {

        if (value == null || value.isBlank()) {
            return false;
        }

        String normalized = value.toLowerCase();
        return LENGTH_PRESSURE_MARKERS.stream().anyMatch(normalized::contains);
    }

    private String shorten(
            String value,
            int maxLength
    ) {

        if (value == null || value.length() <= maxLength) {
            return value == null ? "" : value;
        }

        return value.substring(0, maxLength);
    }

    private record AiEvaluationPayload(
            Integer contentScore,
            Integer communicationScore,
            Integer technicalScore,
            Integer overallScore,
            String feedback,
            String followUpQuestion
    ) {
    }

    private record AiFinalReportPayload(
            Integer overallScore,
            String summary,
            List<String> strengths,
            List<String> weaknesses,
            List<String> recommendations
    ) {
    }
}
