package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.CvScoringSession;
import com.haunc0716.fithire.repository.projection.CvScoringHistoryProjection;
import com.haunc0716.fithire.repository.projection.CvScoringSessionSummaryProjection;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

public interface CvScoringSessionRepository
        extends JpaRepository<CvScoringSession, UUID> {

    @Query("""
            select
                s.id as sessionId,
                s.originalFileName as originalFileName,
                s.overallScore as overallScore,
                s.scoringVersion as scoringVersion,
                s.status as status,
                s.detectedDomain as detectedDomain,
                s.domainConfidence as domainConfidence,
                s.appliedRubric as appliedRubric,
                s.createdAt as createdAt
            from CvScoringSession s
            where s.user.id = :userId
            """)
    Page<CvScoringHistoryProjection>
    findHistoryByUserId(
            @Param("userId")
            Long userId,
            Pageable pageable
    );

    @Query("""
            select
                s.id as id,
                s.user.id as userId,
                s.overallScore as overallScore,
                s.scoringVersion as scoringVersion,
                s.detectedDomain as detectedDomain,
                s.domainConfidence as domainConfidence,
                s.appliedRubric as appliedRubric
            from CvScoringSession s
            where s.id = :sessionId
            """)
    Optional<CvScoringSessionSummaryProjection>
    findSummaryById(
            @Param("sessionId")
            UUID sessionId
    );

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);
}
