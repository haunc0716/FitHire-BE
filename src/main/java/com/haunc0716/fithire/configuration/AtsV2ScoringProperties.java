package com.haunc0716.fithire.configuration;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "app.cv.scoring-v2.weights")
public class AtsV2ScoringProperties {

    private int keyword = 30;
    private int experience = 20;
    private int education = 10;
    private int projectAchievement = 15;
    private int skillsCoverage = 10;
    private int resumeQuality = 10;
    private int bonus = 5;

    public int total() {
        return keyword + experience + education + projectAchievement
                + skillsCoverage + resumeQuality + bonus;
    }
}
