package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;

public interface CvParsingService {

    ParsedCvData parse(
            String cvText
    );
}
