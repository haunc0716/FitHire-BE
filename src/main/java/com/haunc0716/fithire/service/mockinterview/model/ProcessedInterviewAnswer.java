package com.haunc0716.fithire.service.mockinterview.model;

import com.haunc0716.fithire.enums.MockInterviewInputType;

public record ProcessedInterviewAnswer(
        String answerText,
        MockInterviewInputType inputType,
        Integer wordCount,
        Double speechRateWpm,
        Integer fillerWordCount,
        Integer vocalToneScore,
        Integer intonationScore,
        String audioStorageKey,
        String audioUrl,
        String audioMimeType,
        String audioOriginalFileName,
        Long audioSizeBytes,
        Long audioDurationMs,
        Double transcriptConfidence,
        String sttProvider,
        String sttModel
) {
}
