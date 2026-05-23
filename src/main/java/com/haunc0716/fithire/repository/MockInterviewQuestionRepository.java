package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.MockInterviewQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MockInterviewQuestionRepository extends JpaRepository<MockInterviewQuestion, UUID> {

    List<MockInterviewQuestion> findBySessionIdOrderByQuestionOrderAsc(UUID sessionId);

    Optional<MockInterviewQuestion> findTopBySessionIdOrderByQuestionOrderDesc(UUID sessionId);
}

