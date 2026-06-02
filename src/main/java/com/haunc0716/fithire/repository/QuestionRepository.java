package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Question;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface QuestionRepository extends JpaRepository<Question, UUID> {

    List<Question> findByUserIdOrderByCreatedAtDesc(Long userId);

    @Query("SELECT q FROM Question q WHERE LOWER(q.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "OR LOWER(q.content) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
            "ORDER BY q.createdAt DESC")
    List<Question> searchByKeyword(@Param("keyword") String keyword);

    List<Question> findAllByOrderByCreatedAtDesc();
}
