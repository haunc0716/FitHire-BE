package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.User;
import com.haunc0716.fithire.enums.Role;
import com.haunc0716.fithire.enums.UserStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByGoogleId(String googleId);

    Optional<User> findByPasswordResetTokenHash(String passwordResetTokenHash);

    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);

    long countByEmailVerifiedTrueAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(Instant from, Instant to);

    long countByLastLoginAtGreaterThanEqualAndLastLoginAtLessThan(Instant from, Instant to);

    long countByEmailVerifiedTrue();

    long countByStatus(UserStatus status);

    long countByRole(Role role);

    long countByRoleAndEmailVerifiedTrue(Role role);

    long countByRoleAndStatus(Role role, UserStatus status);

    @Query(value = """
        SELECT DATE(created_at) as date, COUNT(*) as count 
        FROM users 
        WHERE role = 'USER'
        GROUP BY DATE(created_at) 
        ORDER BY DATE(created_at) DESC 
        LIMIT 30
        """, nativeQuery = true)
    List<Object[]> countUsersByCreatedAt();

    @Query(value = """
        SELECT DATE(created_at) as date, COUNT(*) as count 
        FROM users 
        WHERE created_at >= ?1 AND created_at < ?2 
        AND role = 'USER'
        GROUP BY DATE(created_at) 
        ORDER BY DATE(created_at) ASC
        """, nativeQuery = true)
    List<Object[]> countUsersByDateRange(Instant from, Instant to);

}
