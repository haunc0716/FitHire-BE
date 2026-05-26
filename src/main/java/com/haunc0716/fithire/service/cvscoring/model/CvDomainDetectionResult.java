package com.haunc0716.fithire.service.cvscoring.model;

import com.haunc0716.fithire.enums.CvDomain;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CvDomainDetectionResult {

    private CvDomain domain;

    private double confidence;

    private String detectionMethod;

    private boolean aiFallbackUsed;

    private int topScore;

    private int secondScore;
}
