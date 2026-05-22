package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.MockInterviewSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MockInterviewSessionRepository extends JpaRepository<MockInterviewSession, UUID> {

    Page<MockInterviewSession> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
}

