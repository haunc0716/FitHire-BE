package com.haunc0716.fithire.configuration;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@Component
@ConfigurationProperties(prefix = "app.interview.session-maintenance")
public class InterviewSessionMaintenanceProperties {

    private boolean enabled = true;

    @Min(1)
    private int inactivityHours = 24;

    @Min(10000)
    private long cleanupIntervalMs = 300000;

    @Min(1)
    private int batchSize = 50;
}
