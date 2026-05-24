package com.haunc0716.fithire.service;

import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.service.mockinterview.model.InterviewFinalReport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface InterviewSessionService {

    MockInterviewSession createSession(
            User user,
            StartMockInterviewRequest request
    );

    MockInterviewSession getOwnedSession(
            Long userId,
            UUID sessionId
    );

    MockInterviewSession markFailed(
            MockInterviewSession session,
            String errorMessage
    );

    MockInterviewSession completeSession(
            MockInterviewSession session,
            InterviewFinalReport finalReport
    );

    MockInterviewSession cancelSession(
            MockInterviewSession session,
            String reason
    );

    Page<MockInterviewSession> getHistory(
            Long userId,
            Pageable pageable
    );
}
