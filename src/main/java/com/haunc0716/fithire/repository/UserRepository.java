package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByGoogleId(String googleId);

    Optional<User> findByPasswordResetTokenHash(String passwordResetTokenHash);

}
