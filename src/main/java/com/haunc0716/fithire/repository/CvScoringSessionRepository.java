package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.CvScoringSession;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CvScoringSessionRepository
        extends JpaRepository<CvScoringSession, UUID> {

    Page<CvScoringSession>
    findByUserIdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );
}