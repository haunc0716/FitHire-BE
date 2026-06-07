package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.MockInterviewFeedback;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MockInterviewFeedbackRepository extends JpaRepository<MockInterviewFeedback, UUID> {

    List<MockInterviewFeedback> findByIsDeletedFalseOrderByCreatedAtDesc();

    Page<MockInterviewFeedback> findByIsDeletedFalseOrderByCreatedAtDesc(Pageable pageable);

    java.util.Optional<MockInterviewFeedback> findByIdAndIsDeletedFalse(UUID id);
}
