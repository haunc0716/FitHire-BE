package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AssessmentAttempt;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentAttemptRepository extends JpaRepository<AssessmentAttempt, UUID> {
}
