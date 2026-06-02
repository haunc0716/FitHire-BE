package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Answer;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnswerRepository extends JpaRepository<Answer, UUID> {

    List<Answer> findByQuestionIdOrderByCreatedAtAsc(UUID questionId);
}
