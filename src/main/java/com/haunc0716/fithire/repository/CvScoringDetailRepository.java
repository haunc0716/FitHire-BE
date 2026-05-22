package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.CvScoringDetail;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CvScoringDetailRepository
        extends JpaRepository<CvScoringDetail, UUID> {

    List<CvScoringDetail>
    findBySessionId(UUID sessionId);
}