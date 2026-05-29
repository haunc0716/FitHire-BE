package com.haunc0716.fithire.service.cvscoring.model;

import com.haunc0716.fithire.enums.CvDomain;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class CvDomainProfile {

    private CvDomain domain;

    private String rubricCode;

    private String rubricName;

    private int formatWeight;

    private int sectionWeight;

    private int keywordWeight;

    private int contentWeight;

    private List<String> detectionKeywords;

    private List<String> keywordLibrary;

    private List<String> actionVerbs;

    private List<String> domainSignals;

    private List<String> aiFocusAreas;
}
