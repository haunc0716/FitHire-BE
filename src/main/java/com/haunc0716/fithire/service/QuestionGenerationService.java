package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.service.mockinterview.model.GeneratedInterviewQuestion;

import java.util.List;

public interface QuestionGenerationService {

    GeneratedInterviewQuestion generateNextQuestion(
            MockInterviewSession session,
            int nextOrder,
            List<MockInterviewQuestion> previousQuestions,
            List<MockInterviewAnswer> previousAnswers,
            String followUpHint
    );
}

