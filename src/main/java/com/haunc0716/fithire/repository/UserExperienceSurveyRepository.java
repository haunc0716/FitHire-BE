package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.UserExperienceSurvey;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserExperienceSurveyRepository extends JpaRepository<UserExperienceSurvey, UUID> {

    boolean existsByUserId(Long userId);

    Optional<UserExperienceSurvey> findByUserId(Long userId);

    @EntityGraph(attributePaths = {"user", "mockInterviewSession"})
    List<UserExperienceSurvey> findTop100ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"user", "mockInterviewSession"})
    List<UserExperienceSurvey> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"user", "mockInterviewSession"})
    List<UserExperienceSurvey> findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(
            LocalDateTime from,
            LocalDateTime to
    );
}
