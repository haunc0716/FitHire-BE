package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.MockInterviewFeedback;
import java.util.Optional;
import java.util.UUID;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MockInterviewFeedbackRepository extends JpaRepository<MockInterviewFeedback, UUID> {

    Optional<MockInterviewFeedback> findBySessionIdAndSessionUserId(UUID sessionId, Long userId);

    @EntityGraph(attributePaths = {"session", "session.user"})
    List<MockInterviewFeedback> findTop100ByOrderByCreatedAtDesc();
}
