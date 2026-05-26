package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.AiFeedbackResult;
import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;

public interface AiFeedbackService {

    AiFeedbackResult generateFeedback(
            AtsAnalysisResult atsAnalysisResult,
            String jobDescription,
            CvDomainProfile domainProfile,
            Long userId,
            String referenceId
    );
}
