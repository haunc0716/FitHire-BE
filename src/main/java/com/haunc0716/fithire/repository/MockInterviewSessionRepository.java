package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.MockInterviewSession;
import com.haunc0716.fithire.enums.MockInterviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.UUID;

public interface MockInterviewSessionRepository extends JpaRepository<MockInterviewSession, UUID> {

    Page<MockInterviewSession> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    Page<MockInterviewSession> findByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            MockInterviewStatus status,
            LocalDateTime updatedBefore,
            Pageable pageable
    );

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);
}
