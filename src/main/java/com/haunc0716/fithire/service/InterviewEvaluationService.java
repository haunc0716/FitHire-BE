package com.haunc0716.fithire.service;

import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.entity.MockInterviewQuestion;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.service.mockinterview.model.InterviewAnswerEvaluation;
import com.haunc0716.fithire.service.mockinterview.model.InterviewFinalReport;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;

import java.util.List;

public interface InterviewEvaluationService {

    InterviewAnswerEvaluation evaluateAnswer(
            MockInterviewSession session,
            MockInterviewQuestion question,
            ProcessedInterviewAnswer processedAnswer,
            List<MockInterviewAnswer> previousAnswers
    );

    InterviewFinalReport buildFinalReport(
            MockInterviewSession session,
            List<MockInterviewQuestion> questions,
            List<MockInterviewAnswer> answers
    );
}

