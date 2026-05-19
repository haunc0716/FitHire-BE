package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.service.mockinterview.model.ProcessedInterviewAnswer;

public interface AnswerProcessingService {

    ProcessedInterviewAnswer process(
            SubmitMockInterviewAnswerRequest request
    );
}

