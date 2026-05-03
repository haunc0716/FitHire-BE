package com.haunc0716.fithire.repository;

import com.haunc0716.fithire.entity.RefreshToken;
import com.haunc0716.fithire.entity.User;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHashAndRevokedAtIsNull(String tokenHash);

    @Modifying
    @Query("update RefreshToken rt set rt.revokedAt = :revokedAt where rt.user = :user and rt.revokedAt is null")
    int revokeAllActiveByUser(@Param("user") User user, @Param("revokedAt") Instant revokedAt);
}
