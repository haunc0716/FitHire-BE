package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AssessmentAttempt;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, UUID> {

    Optional<AssessmentAttempt> findTopByUser_IdOrderBySubmittedAtDesc(Long userId);

    List<AssessmentAttempt> findByUser_IdOrderBySubmittedAtDesc(Long userId);
}
