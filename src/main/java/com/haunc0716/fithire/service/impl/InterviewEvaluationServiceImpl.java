package com.haunc0716.fithire.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.enums.AiUseCase;
import com.haunc0716.fithire.service.InterviewEvaluationService;
import com.haunc0716.fithire.service.InterviewAiClient;
import com.haunc0716.fithire.service.mockinterview.model.InterviewAnswerEvaluation;
import com.haunc0716.fithire.service.mockinterview.model.InterviewFinalReport;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class InterviewEvaluationServiceImpl
        implements InterviewEvaluationService {

    private static final int VOICE_PACE_MIN_WPM = 115;
    private static final int VOICE_PACE_MAX_WPM = 150;
    private static final Set<String> STOPWORDS =
            Set.of(
                    "la", "là", "va", "và", "the", "to", "for", "a", "an",
                    "toi", "tôi", "ban", "bạn", "cua", "của", "trong", "with",
                    "that", "this", "is", "are", "be", "nhung", "nhưng"
            );

    private final InterviewAiClient interviewAiClient;
    private final ObjectMapper objectMapper;

    @Override
    public InterviewAnswerEvaluation evaluateAnswer(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer,
            List<MockInterviewAnswer> previousAnswers
    ) {

        Optional<InterviewAnswerEvaluation> aiEvaluation =
                evaluateByAi(
                        session,
                        question,
                        processedAnswer,
                        previousAnswers
                );

        return aiEvaluation.orElseGet(
                () -> evaluateByHeuristic(
                        session,
                        question,
                        processedAnswer
                )
        );
    }

    @Override
    public InterviewFinalReport buildFinalReport(
            MockInterviewSession session,
            List<MockInterviewQuestion> questions,
            List<MockInterviewAnswer> answers
    ) {

        Optional<InterviewFinalReport> aiReport =
                buildReportByAi(
                        session,
                        questions,
                        answers
                );

        return aiReport.orElseGet(
                () -> buildReportByHeuristic(
                        answers
                )
        );
    }

    private Optional<InterviewAnswerEvaluation> evaluateByAi(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer,
            List<MockInterviewAnswer> previousAnswers
    ) {

        String prompt =
                """
                You are an interview evaluator AI.
                Evaluate one interview answer.
                Return ONLY JSON:
                {
                  "contentScore": 0,
                  "communicationScore": 0,
                  "technicalScore": 0,
                  "overallScore": 0,
                  "feedback": "",
                  "followUpQuestion": ""
                }

                RULES:
                - scoring range: 0..100
                - consider clarity, relevance, technical depth
                - for communication, prioritize speech metrics:
                  pace target 115-150 WPM
                  filler words lower is better
                - feedback <= 80 words
                - followUpQuestion must be one concise question

                CONTEXT:
                industry=%s
                level=%s
                interviewType=%s
                question=%s
                answer=%s
                wordCount=%d
                speechRateWpm=%s
                fillerWordCount=%s
                vocalToneScore=%s
                intonationScore=%s
                previousAnswerCount=%d
                """
                        .formatted(
                                session.getIndustry(),
                                session.getLevel(),
                                session.getInterviewType(),
                                question.getQuestionText(),
                                processedAnswer.answerText(),
                                processedAnswer.wordCount(),
                                processedAnswer.speechRateWpm(),
                                processedAnswer.fillerWordCount(),
                                processedAnswer.vocalToneScore(),
                                processedAnswer.intonationScore(),
                                previousAnswers == null ? 0 : previousAnswers.size()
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
                            AiUseCase.MOCK_INTERVIEW_EVALUATION,
                            userId,
                            session.getId().toString()
                    );
        } catch (Exception ex) {
            return Optional.empty();
        }

        try {
            AiEvaluationPayload payload =
                    objectMapper.readValue(
                            raw,
                            AiEvaluationPayload.class
                    );

            if (payload.feedback == null ||
                    payload.feedback.isBlank()) {
                return Optional.empty();
            }

            return Optional.of(
                    new InterviewAnswerEvaluation(
                            clampScore(payload.contentScore),
                            clampScore(payload.communicationScore),
                            clampScore(payload.technicalScore),
                            clampScore(payload.overallScore),
                            payload.feedback.trim(),
                            sanitizeFollowUp(payload.followUpQuestion)
                    )
            );
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private InterviewAnswerEvaluation evaluateByHeuristic(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer
    ) {

        int relevanceScore =
                evaluateRelevance(
                        question.getQuestionText(),
                        processedAnswer.answerText()
                );

        int structureScore =
                evaluateStructure(
                        processedAnswer.wordCount()
                );

        int contentScore =
                clampScore(
                        Math.round(
                                relevanceScore * 0.6f
                                        + structureScore * 0.4f
                        )
                );

        int technicalScore =
                evaluateTechnicalDepth(
                        processedAnswer.answerText(),
                        processedAnswer.wordCount(),
                        session.getLevel()
                );

        int communicationScore =
                evaluateCommunication(
                        processedAnswer
                );

        int overallScore =
                clampScore(
                        Math.round(
                                contentScore * 0.45f
                                        + technicalScore * 0.35f
                                        + communicationScore * 0.20f
                        )
                );

        String feedback =
                buildFeedback(
                        contentScore,
                        technicalScore,
                        communicationScore
                );

        String followUpQuestion =
                buildFollowUpQuestion(
                        overallScore,
                        question.getCategory()
                );

        return new InterviewAnswerEvaluation(
                contentScore,
                communicationScore,
                technicalScore,
                overallScore,
                feedback,
                followUpQuestion
        );
    }

    private Optional<InterviewFinalReport> buildReportByAi(
            MockInterviewSession session,
            List<MockInterviewQuestion> questions,
            List<MockInterviewAnswer> answers
    ) {

        if (answers == null || answers.isEmpty()) {
            return Optional.empty();
        }

        String qaSummary =
                buildQaSummary(questions, answers);

        String prompt =
                """
                You are an interview coach AI.
                Build a final interview report.
                Return ONLY JSON:
                {
                  "overallScore": 0,
                  "summary": "",
                  "strengths": [],
                  "weaknesses": [],
                  "recommendations": []
                }

                RULES:
                - scores 0..100
                - summary <= 100 words
                - strengths/weaknesses/recommendations each 3-5 bullet points

                CONTEXT:
                industry=%s
                level=%s
                interviewType=%s
                questionCount=%d
                answeredCount=%d
                qaSummary=%s
                """
                        .formatted(
                                session.getIndustry(),
                                session.getLevel(),
                                session.getInterviewType(),
                                questions == null ? 0 : questions.size(),
                                answers.size(),
                                qaSummary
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
                            AiUseCase.MOCK_INTERVIEW_FINAL_REPORT,
                            userId,
                            session.getId().toString()
                    );
        } catch (Exception ex) {
            return Optional.empty();
        }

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
                return Optional.empty();
            }

            return Optional.of(
                    new InterviewFinalReport(
                            clampScore(payload.overallScore),
                            payload.summary.trim(),
                            strengths,
                            weaknesses,
                            recommendations
                    )
            );
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private InterviewFinalReport buildReportByHeuristic(
            List<MockInterviewAnswer> answers
    ) {

        if (answers == null || answers.isEmpty()) {
            return new InterviewFinalReport(
                    0,
                    "Phiên phỏng vấn chưa có đủ dữ liệu để đánh giá.",
                    List.of(),
                    List.of("Chưa có câu trả lời nào được ghi nhận."),
                    List.of("Hãy trả lời ít nhất 3-5 câu để AI có dữ liệu đánh giá chính xác hơn.")
            );
        }

        int avgContent =
                averageScore(
                        answers.stream()
                                .map(MockInterviewAnswer::getContentScore)
                                .toList()
                );

        int avgTechnical =
                averageScore(
                        answers.stream()
                                .map(MockInterviewAnswer::getTechnicalScore)
                                .toList()
                );

        int avgCommunication =
                averageScore(
                        answers.stream()
                                .map(MockInterviewAnswer::getCommunicationScore)
                                .toList()
                );

        int overall =
                averageScore(
                        answers.stream()
                                .map(MockInterviewAnswer::getOverallScore)
                                .toList()
                );

        List<String> strengths =
                new ArrayList<>();
        List<String> weaknesses =
                new ArrayList<>();
        List<String> recommendations =
                new ArrayList<>();

        if (avgContent >= 75) {
            strengths.add("Câu trả lời bám sát câu hỏi và có cấu trúc rõ ràng.");
        } else {
            weaknesses.add("Một số câu trả lời chưa đi thẳng vào trọng tâm câu hỏi.");
            recommendations.add("Áp dụng khung STAR để trả lời ngắn gọn, đúng trọng tâm.");
        }

        if (avgTechnical >= 75) {
            strengths.add("Thể hiện nền tảng kỹ thuật khá vững và có lập luận.");
        } else {
            weaknesses.add("Chiều sâu kỹ thuật chưa ổn định ở các câu hỏi chuyên môn.");
            recommendations.add("Bổ sung ví dụ kỹ thuật cụ thể, nêu rõ quyết định và trade-off.");
        }

        if (avgCommunication >= 75) {
            strengths.add("Khả năng diễn đạt và tính tự tin trong giao tiếp khá tốt.");
        } else {
            weaknesses.add("Nhịp nói hoặc độ trôi chảy chưa nhất quán.");
            recommendations.add("Giữ tốc độ nói trong khoảng 115-150 WPM và giảm filler words.");
        }

        if (strengths.isEmpty()) {
            strengths.add("Bạn có tinh thần hợp tác và hoàn thành đầy đủ các câu hỏi.");
        }

        if (weaknesses.isEmpty()) {
            weaknesses.add("Cần tiếp tục luyện tập để duy trì chất lượng câu trả lời ổn định.");
        }

        if (recommendations.isEmpty()) {
            recommendations.add("Luyện thêm các câu hỏi tình huống để tăng phản xạ phỏng vấn.");
        }

        String summary =
                "Buổi phỏng vấn cho thấy mức độ sẵn sàng ở mức "
                        + overall
                        + "/100. Bạn có thể tăng điểm nhanh bằng cách trả lời có cấu trúc hơn, "
                        + "đưa thêm ví dụ định lượng và giữ nhịp giao tiếp ổn định.";

        return new InterviewFinalReport(
                overall,
                summary,
                trimToMaxItems(strengths, 5),
                trimToMaxItems(weaknesses, 5),
                trimToMaxItems(recommendations, 5)
        );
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

    private int evaluateRelevance(
            String question,
            String answer
    ) {

        Set<String> questionTokens =
                tokenize(question);
        Set<String> answerTokens =
                tokenize(answer);

        if (questionTokens.isEmpty() ||
                answerTokens.isEmpty()) {
            return 45;
        }

        long matched =
                questionTokens.stream()
                        .filter(answerTokens::contains)
                        .count();

        double ratio =
                (double) matched / questionTokens.size();

        int base =
                (int) Math.round(45 + ratio * 50);

        return clampScore(base);
    }

    private int evaluateStructure(
            int wordCount
    ) {

        if (wordCount < 20) {
            return 45;
        }
        if (wordCount < 50) {
            return 65;
        }
        if (wordCount <= 120) {
            return 80;
        }
        if (wordCount <= 220) {
            return 88;
        }
        return 75;
    }

    private int evaluateTechnicalDepth(
            String answerText,
            int wordCount,
            String level
    ) {

        String normalized =
                answerText.toLowerCase(Locale.ROOT);

        List<String> technicalKeywords =
                List.of(
                        "architecture", "system design", "scalability", "performance",
                        "api", "database", "cache", "queue", "testing", "ci/cd",
                        "microservice", "trade-off", "latency", "monitoring", "security",
                        "react", "spring", "sql", "redis", "kafka", "docker"
                );

        long matchedKeywords =
                technicalKeywords.stream()
                        .filter(normalized::contains)
                        .count();

        int depthScore =
                50 + (int) Math.min(30, matchedKeywords * 5);

        if (wordCount > 80) {
            depthScore += 8;
        } else if (wordCount < 25) {
            depthScore -= 10;
        }

        String lv =
                level == null ? "" : level.toLowerCase(Locale.ROOT);
        if (lv.contains("senior")) {
            depthScore -= 3;
        } else if (lv.contains("intern") || lv.contains("fresher")) {
            depthScore += 5;
        }

        return clampScore(depthScore);
    }

    private int evaluateCommunication(
            ProcessedInterviewAnswer processedAnswer
    ) {

        int paceScore =
                scorePacing(
                        processedAnswer.speechRateWpm()
                );

        int fillerScore =
                scoreFillerWords(
                        processedAnswer.fillerWordCount()
                );

        int toneScore =
                processedAnswer.vocalToneScore() == null
                        ? 70
                        : clampScore(processedAnswer.vocalToneScore());

        int intonationScore =
                processedAnswer.intonationScore() == null
                        ? 70
                        : clampScore(processedAnswer.intonationScore());

        int communicationScore =
                clampScore(
                        Math.round(
                                paceScore * 0.40f
                                        + fillerScore * 0.30f
                                        + toneScore * 0.15f
                                        + intonationScore * 0.15f
                        )
                );

        if (processedAnswer.wordCount() < 20) {
            communicationScore =
                    clampScore(communicationScore - 8);
        }

        return communicationScore;
    }

    private int scorePacing(
            Double speechRateWpm
    ) {

        if (speechRateWpm == null) {
            return 70;
        }

        if (speechRateWpm >= VOICE_PACE_MIN_WPM &&
                speechRateWpm <= VOICE_PACE_MAX_WPM) {
            return 92;
        }

        if ((speechRateWpm >= 100 && speechRateWpm < VOICE_PACE_MIN_WPM) ||
                (speechRateWpm > VOICE_PACE_MAX_WPM && speechRateWpm <= 165)) {
            return 76;
        }

        return 58;
    }

    private int scoreFillerWords(
            Integer fillerWordCount
    ) {

        if (fillerWordCount == null) {
            return 70;
        }

        if (fillerWordCount <= 2) {
            return 90;
        }
        if (fillerWordCount <= 5) {
            return 75;
        }
        if (fillerWordCount <= 10) {
            return 60;
        }

        return 45;
    }

    private String buildFeedback(
            int contentScore,
            int technicalScore,
            int communicationScore
    ) {

        StringBuilder feedback =
                new StringBuilder();

        if (contentScore >= 75) {
            feedback.append("Câu trả lời bám sát câu hỏi, cấu trúc khá rõ. ");
        } else {
            feedback.append("Cần đi thẳng vào trọng tâm câu hỏi hơn và tổ chức ý mạch lạc hơn. ");
        }

        if (technicalScore >= 75) {
            feedback.append("Bạn thể hiện được chiều sâu kỹ thuật tốt. ");
        } else {
            feedback.append("Nên bổ sung ví dụ kỹ thuật cụ thể và phân tích trade-off rõ hơn. ");
        }

        if (communicationScore >= 75) {
            feedback.append("Giao tiếp tự tin và dễ theo dõi.");
        } else {
            feedback.append("Giữ nhịp nói ổn định trong 115-150 WPM và hạn chế filler words.");
        }

        return feedback.toString().trim();
    }

    private String buildFollowUpQuestion(
            int overallScore,
            String questionCategory
    ) {

        if (overallScore < 60) {
            return "Bạn có thể trả lời lại theo khung STAR và nêu rõ kết quả định lượng không?";
        }

        if ("technical".equalsIgnoreCase(questionCategory)) {
            return "Trong giải pháp đó, bạn đã cân nhắc trade-off hiệu năng và chi phí như thế nào?";
        }

        if ("behavioral".equalsIgnoreCase(questionCategory)) {
            return "Bạn có thể chia sẻ rõ hơn về bài học rút ra và cách áp dụng ở dự án sau không?";
        }

        return "Nếu làm lại tình huống đó, bạn sẽ cải thiện điều gì để kết quả tốt hơn?";
    }

    private int averageScore(
            List<Integer> values
    ) {

        List<Integer> filtered =
                values.stream()
                        .filter(Objects::nonNull)
                        .map(this::clampScore)
                        .toList();

        if (filtered.isEmpty()) {
            return 0;
        }

        return clampScore(
                (int) Math.round(
                        filtered.stream()
                                .mapToInt(Integer::intValue)
                                .average()
                                .orElse(0)
                )
        );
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

    private List<String> trimToMaxItems(
            List<String> values,
            int maxItems
    ) {

        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(item -> !item.isBlank())
                .limit(maxItems)
                .toList();
    }

    private Set<String> tokenize(
            String text
    ) {

        if (text == null || text.isBlank()) {
            return Set.of();
        }

        return Arrays.stream(
                        text.toLowerCase(Locale.ROOT)
                                .split("[^\\p{L}\\p{Nd}]+")
                )
                .map(String::trim)
                .filter(token -> token.length() >= 2)
                .filter(token -> !STOPWORDS.contains(token))
                .collect(Collectors.toSet());
    }

    private int clampScore(
            Integer score
    ) {

        if (score == null) {
            return 0;
        }

        return Math.max(0, Math.min(100, score));
    }

    private String sanitizeFollowUp(
            String value
    ) {

        if (value == null || value.isBlank()) {
            return "Bạn có thể chia sẻ thêm một ví dụ thực tế liên quan đến câu trả lời vừa rồi không?";
        }

        String normalized =
                value.trim();

        if (!normalized.endsWith("?")) {
            return normalized + "?";
        }

        return normalized;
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
