package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.Tag;
import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.entity.UserTag;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserTagRepository extends JpaRepository<UserTag, UUID> {

    List<UserTag> findByUserId(Long userId);

    List<UserTag> findByUserIdAndSource(Long userId, String source);

    boolean existsByUserId(Long userId);

    boolean existsByUserIdAndSource(Long userId, String source);

    Optional<UserTag> findByUserAndTagAndSource(User user, Tag tag, String source);

    void deleteByUserIdAndSource(Long userId, String source);
}
