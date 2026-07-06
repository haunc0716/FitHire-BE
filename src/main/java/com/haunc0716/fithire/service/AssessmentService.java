package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.assessment.request.SubmitAssessmentRequest;
import com.haunc0716.fithire.dto.assessment.response.AssessmentQuestionResponse;
import com.haunc0716.fithire.dto.assessment.response.SubmitAssessmentResponse;
import java.util.List;

public interface AssessmentService {

    List<AssessmentQuestionResponse> getActiveQuestions();

    SubmitAssessmentResponse submitAnswers(Long userId, SubmitAssessmentRequest request);

    SubmitAssessmentResponse getLatestResult(Long userId);
}
