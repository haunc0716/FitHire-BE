package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.KeywordEvaluation;

public interface KeywordMatchingService {

    KeywordEvaluation evaluate(
            String cvText,
            String jobDescription
    );
}
