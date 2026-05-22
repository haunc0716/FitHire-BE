package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;

public interface AiFeedbackService {

    AiFeedbackResult generateFeedback(
            AtsAnalysisResult atsAnalysisResult,
            String jobDescription,
            Long userId,
            String referenceId
    );
}
