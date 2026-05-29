package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AssessmentAnswer;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentAnswerRepository extends JpaRepository<AssessmentAnswer, UUID> {
}
