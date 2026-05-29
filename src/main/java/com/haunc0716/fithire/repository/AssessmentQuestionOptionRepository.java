package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.AssessmentQuestionOption;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentQuestionOptionRepository extends JpaRepository<AssessmentQuestionOption, UUID> {

    List<AssessmentQuestionOption> findByQuestionIdIn(List<UUID> questionIds);
}
