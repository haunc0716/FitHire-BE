package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.CvScoringFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CvScoringFeedbackRepository
        extends JpaRepository<CvScoringFeedback, UUID> {

    List<CvScoringFeedback>
    findBySessionId(UUID sessionId);
}