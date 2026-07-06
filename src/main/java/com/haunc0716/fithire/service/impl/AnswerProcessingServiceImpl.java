package com.haunc0716.fithire.service.impl;

import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.enums.MockInterviewInputType;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.service.AnswerProcessingService;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class AnswerProcessingServiceImpl
        implements AnswerProcessingService {

    private static final int MIN_MEANINGFUL_ANSWER_LENGTH = 2;

    @Override
    public ProcessedInterviewAnswer process(
            SubmitMockInterviewAnswerRequest request
    ) {

        String normalizedAnswer =
                normalizeAnswer(
                        request.getAnswerText()
                );

        return new ProcessedInterviewAnswer(
                normalizedAnswer,
                request.getInputType() == null
                        ? MockInterviewInputType.TEXT
                        : request.getInputType(),
                countWords(normalizedAnswer),
                request.getSpeechRateWpm(),
                request.getFillerWordCount(),
                request.getVocalToneScore(),
                request.getIntonationScore(),
                request.getAudioStorageKey(),
                request.getAudioUrl(),
                request.getAudioMimeType(),
                request.getAudioOriginalFileName(),
                request.getAudioSizeBytes(),
                request.getAudioDurationMs(),
                request.getTranscriptConfidence(),
                request.getSttProvider(),
                request.getSttModel()
        );
    }

    private String normalizeAnswer(
            String value
    ) {

        if (value == null ||
                value.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "answerText is required."
            );
        }

        String trimmed =
                value.trim();

        if (trimmed.length() < MIN_MEANINGFUL_ANSWER_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "answerText is too short."
            );
        }

        return trimmed;
    }

    private int countWords(
            String answer
    ) {

        if (answer.isBlank()) {
            return 0;
        }

        return answer
                .trim()
                .split("\\s+")
                .length;
    }
}
