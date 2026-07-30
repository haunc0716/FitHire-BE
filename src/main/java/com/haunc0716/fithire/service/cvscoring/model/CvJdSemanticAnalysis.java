package com.haunc0716.fithire.service.cvscoring.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CvJdSemanticAnalysis {

    private List<String> requiredSkills;
    private List<String> preferredSkills;
    private List<String> cvSkills;
    private Map<String, List<String>> skillAliases;

    private Double requiredExperienceYears;
    private Double candidateExperienceYears;
    private Integer experienceMatchPercent;
    private Integer educationMatchPercent;
    private Integer projectRelevancePercent;
    private Integer achievementQualityPercent;
    private Integer bonusMatchPercent;

    private List<String> experiences;
    private List<String> education;
    private List<String> projects;
    private List<String> achievements;
    private List<String> certificates;
    private List<String> languages;
    private List<String> semanticEvidence;
}
