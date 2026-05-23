package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.MockInterviewAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MockInterviewAnswerRepository extends JpaRepository<MockInterviewAnswer, UUID> {

    List<MockInterviewAnswer> findBySessionIdOrderByCreatedAtAsc(UUID sessionId);

    java.util.Optional<MockInterviewAnswer> findByIdAndSessionUserId(UUID answerId, Long userId);
}
