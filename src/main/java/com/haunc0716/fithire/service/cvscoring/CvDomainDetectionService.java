package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.CvDomainDetectionResult;

public interface CvDomainDetectionService {

    CvDomainDetectionResult detect(
            String cvText,
            Long userId,
            String referenceId
    );
}
