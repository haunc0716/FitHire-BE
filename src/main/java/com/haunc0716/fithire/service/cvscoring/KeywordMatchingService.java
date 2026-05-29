package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.KeywordEvaluation;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;

public interface KeywordMatchingService {

    KeywordEvaluation evaluate(
            String cvText,
            String jobDescription,
            CvDomainProfile domainProfile
    );
}
