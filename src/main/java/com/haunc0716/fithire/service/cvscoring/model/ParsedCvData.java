package com.haunc0716.fithire.service.cvscoring.model;

import lombok.Builder;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class ParsedCvData {

    private String rawText;

    private List<String> skills;

    private List<String> experiences;

    private List<String> projects;

    private List<String> education;

    private boolean hasSummary;

    private boolean hasEmail;

    private boolean hasPhone;

    private Map<String, List<String>> sectionLines;
}
