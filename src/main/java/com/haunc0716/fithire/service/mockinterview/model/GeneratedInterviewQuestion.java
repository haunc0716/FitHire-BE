package com.haunc0716.fithire.service.mockinterview.model;

import com.haunc0716.fithire.enums.MockInterviewQuestionSource;

public record GeneratedInterviewQuestion(
        String questionText,
        String category,
        MockInterviewQuestionSource source
) {
}

