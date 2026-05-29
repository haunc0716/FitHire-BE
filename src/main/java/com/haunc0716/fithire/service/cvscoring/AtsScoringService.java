package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.AtsAnalysisResult;
import com.haunc0716.fithire.service.cvscoring.model.CvDomainProfile;
import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;

public interface AtsScoringService {

    AtsAnalysisResult analyze(
            ParsedCvData parsedCvData,
            String jobDescription,
            CvDomainProfile domainProfile
    );
}
