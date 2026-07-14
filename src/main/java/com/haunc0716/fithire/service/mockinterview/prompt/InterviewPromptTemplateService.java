package com.haunc0716.fithire.service.mockinterview.prompt;

import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

@Service
public class InterviewPromptTemplateService {

    private static final String QUESTION_TEMPLATE_KEY = "question_generation";
    private static final String EVALUATION_TEMPLATE_KEY = "answer_evaluation";
    private static final String FINAL_REPORT_TEMPLATE_KEY = "final_report";
    private static final String JD_VALIDATION_TEMPLATE_KEY = "jd_validation";

    private final ResourceLoader resourceLoader;

    private String questionTemplate;
    private String evaluationTemplate;
    private String finalReportTemplate;
    private String jdValidationTemplate;

    public InterviewPromptTemplateService(
            ResourceLoader resourceLoader
    ) {
        this.resourceLoader = resourceLoader;
    }

    @PostConstruct
    void initTemplates() {
        questionTemplate =
                loadTemplate(QUESTION_TEMPLATE_KEY);
        evaluationTemplate =
                loadTemplate(EVALUATION_TEMPLATE_KEY);
        finalReportTemplate =
                loadTemplate(FINAL_REPORT_TEMPLATE_KEY);
        jdValidationTemplate =
                loadTemplate(JD_VALIDATION_TEMPLATE_KEY);
    }

    public String buildJdValidationPrompt(
            String jd,
            int requestedQuestionCount
    ) {

        return applyValues(
                jdValidationTemplate,
                Map.of(
                        "jd", safe(jd),
                        "requestedQuestionCount", String.valueOf(requestedQuestionCount)
                )
        );
    }

    public String buildQuestionPrompt(
            MockInterviewSession session,
            int nextOrder,
            String recentQuestions,
            String recentAnswers
    ) {

        return applyValues(
                questionTemplate,
                Map.of(
                        "level", safe(session.getLevel()),
                        "interviewType", safe(session.getInterviewType()),
                        "questionOrder", String.valueOf(nextOrder),
                        "totalQuestions", String.valueOf(session.getTargetQuestionCount()),
                        "jd", safe(session.getJobDescription()),
                        "recentQuestions", safe(recentQuestions),
                        "recentAnswers", safe(recentAnswers)
                )
        );
    }

    public String buildAnswerEvaluationPrompt(
            MockInterviewSession session,
            String questionText,
            ProcessedInterviewAnswer processedAnswer,
            int previousAnswerCount
    ) {

        return applyValues(
                evaluationTemplate,
                Map.ofEntries(
                        Map.entry("level", safe(session.getLevel())),
                        Map.entry("interviewType", safe(session.getInterviewType())),
                        Map.entry("question", safe(questionText)),
                        Map.entry("answer", safe(processedAnswer.answerText())),
                        Map.entry("wordCount", String.valueOf(processedAnswer.wordCount())),
                        Map.entry("speechRateWpm", valueOf(processedAnswer.speechRateWpm())),
                        Map.entry("fillerWordCount", valueOf(processedAnswer.fillerWordCount())),
                        Map.entry("vocalToneScore", valueOf(processedAnswer.vocalToneScore())),
                        Map.entry("intonationScore", valueOf(processedAnswer.intonationScore())),
                        Map.entry("previousAnswerCount", String.valueOf(previousAnswerCount))
                )
        );
    }

    public String buildFinalReportPrompt(
            MockInterviewSession session,
            int questionCount,
            int answeredCount,
            String qaSummary
    ) {

        return applyValues(
                finalReportTemplate,
                Map.of(
                        "level", safe(session.getLevel()),
                        "interviewType", safe(session.getInterviewType()),
                        "questionCount", String.valueOf(questionCount),
                        "answeredCount", String.valueOf(answeredCount),
                        "qaSummary", safe(qaSummary)
                )
        );
    }

    private String loadTemplate(
            String templateName
    ) {

        String path =
                "classpath:prompts/interview/" + templateName + ".txt";

        Resource resource =
                resourceLoader.getResource(path);

        if (!resource.exists()) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không tim thay prompt template: " + templateName
            );
        }

        try {
            return StreamUtils.copyToString(
                    resource.getInputStream(),
                    StandardCharsets.UTF_8
            );
        } catch (IOException ex) {
            throw new ApiException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Không thể đọc prompt template: " + templateName
            );
        }
    }

    private String applyValues(
            String template,
            Map<String, String> values
    ) {

        String result = template;

        for (Map.Entry<String, String> entry : values.entrySet()) {
            result =
                    result.replace(
                            "{{" + entry.getKey() + "}}",
                            safe(entry.getValue())
                    );
        }

        return result;
    }

    private String safe(
            String value
    ) {
        return value == null ? "" : value;
    }

    private String valueOf(
            Object value
    ) {
        return value == null ? "" : String.valueOf(value);
    }
}
