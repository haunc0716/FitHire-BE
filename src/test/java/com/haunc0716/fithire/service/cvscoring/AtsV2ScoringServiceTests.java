package com.haunc0716.fithire.service.cvscoring;

import com.haunc0716.fithire.configuration.AtsV2ScoringProperties;
import com.haunc0716.fithire.service.cvscoring.model.AtsV2ScoreResult;
import com.haunc0716.fithire.service.cvscoring.model.CvJdSemanticAnalysis;
import com.haunc0716.fithire.service.cvscoring.model.ParsedCvData;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AtsV2ScoringServiceTests {

    private final AtsV2ScoringService service =
            new AtsV2ScoringService(new AtsV2ScoringProperties());

    @Test
    void calculatesSevenCriteriaInJavaAndUsesAliases() {
        ParsedCvData cv = ParsedCvData.builder()
                .rawText("email@example.com +84 900 000 000 Improved throughput by 35%")
                .skills(List.of("Java", "RESTful API", "Docker"))
                .experiences(List.of("Backend Developer", "Built APIs"))
                .projects(List.of("Hiring platform"))
                .education(List.of("Software Engineering"))
                .hasSummary(true)
                .hasEmail(true)
                .hasPhone(true)
                .sectionLines(Map.of(
                        "summary", List.of("Summary"),
                        "skills", List.of("Java"),
                        "experience", List.of("Backend Developer"),
                        "projects", List.of("Hiring platform"),
                        "education", List.of("Software Engineering")
                ))
                .build();

        CvJdSemanticAnalysis semantic = CvJdSemanticAnalysis.builder()
                .requiredSkills(List.of("Java", "REST API", "Docker"))
                .preferredSkills(List.of("AWS"))
                .cvSkills(List.of("Java", "RESTful API", "Docker"))
                .skillAliases(Map.of("REST API", List.of("RESTful API", "REST services")))
                .experienceMatchPercent(80)
                .educationMatchPercent(70)
                .projectRelevancePercent(90)
                .achievementQualityPercent(80)
                .bonusMatchPercent(40)
                .semanticEvidence(List.of("Relevant backend experience"))
                .build();

        AtsV2ScoreResult result = service.score(cv, semantic);

        assertThat(result.getKeywordScore()).isEqualTo(24);
        assertThat(result.getExperienceScore()).isEqualTo(16);
        assertThat(result.getEducationScore()).isEqualTo(7);
        assertThat(result.getProjectAchievementScore()).isEqualTo(13);
        assertThat(result.getSkillsCoverageScore()).isEqualTo(8);
        assertThat(result.getResumeQualityScore()).isEqualTo(10);
        assertThat(result.getBonusScore()).isEqualTo(2);
        assertThat(result.getTotalScore()).isEqualTo(80);
        assertThat(result.getMatchedKeywords()).containsExactly("Java", "REST API", "Docker");
        assertThat(result.getMissingKeywords()).containsExactly("AWS");
    }

    @Test
    void neverAwardsFullKeywordScoreWhenJobRequirementsAreUnavailable() {
        ParsedCvData cv = ParsedCvData.builder()
                .rawText("Simple CV")
                .skills(List.of("Java", "Spring Boot"))
                .experiences(List.of())
                .projects(List.of())
                .education(List.of())
                .sectionLines(Map.of())
                .build();

        CvJdSemanticAnalysis semantic = CvJdSemanticAnalysis.builder()
                .requiredSkills(List.of())
                .preferredSkills(List.of())
                .cvSkills(List.of("Java", "Spring Boot"))
                .skillAliases(Map.of())
                .experienceMatchPercent(0)
                .educationMatchPercent(0)
                .projectRelevancePercent(0)
                .achievementQualityPercent(0)
                .bonusMatchPercent(0)
                .build();

        AtsV2ScoreResult result = service.score(cv, semantic);

        assertThat(result.getKeywordScore()).isEqualTo(6);
        assertThat(result.getTotalScore()).isBetween(0, 100);
    }
}
