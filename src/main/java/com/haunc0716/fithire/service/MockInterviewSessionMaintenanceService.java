package com.haunc0716.fithire.service;

import com.haunc0716.fithire.configuration.InterviewSessionMaintenanceProperties;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.enums.MockInterviewStatus;
import com.haunc0716.fithire.repository.MockInterviewSessionRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MockInterviewSessionMaintenanceService {

    private final InterviewSessionMaintenanceProperties maintenanceProperties;
    private final MockInterviewSessionRepository sessionRepository;
    private final InterviewSessionService interviewSessionService;

    @Scheduled(
            fixedDelayString = "${app.interview.session-maintenance.cleanup-interval-ms:300000}"
    )
    @Transactional
    public void cancelInactiveInProgressSessions() {

        if (!maintenanceProperties.isEnabled()) {
            return;
        }

        int inactivityHours = Math.max(1, maintenanceProperties.getInactivityHours());
        int batchSize = Math.max(1, maintenanceProperties.getBatchSize());

        LocalDateTime threshold = LocalDateTime.now().minusHours(inactivityHours);

        var staleSessions = sessionRepository.findByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                MockInterviewStatus.IN_PROGRESS,
                threshold,
                PageRequest.of(0, batchSize)
        );

        for (MockInterviewSession session : staleSessions.getContent()) {
            interviewSessionService.cancelSession(
                    session,
                    "Cancelled automatically due to inactivity."
            );
        }

        if (!staleSessions.isEmpty()) {
            log.info(
                    "Cancelled {} inactive mock interview sessions (threshold={}h).",
                    staleSessions.getNumberOfElements(),
                    inactivityHours
            );
        }
    }
}
