package com.dms.auth.repository;

import com.dms.auth.entity.UserSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {

    Optional<UserSession> findByRefreshTokenHash(String refreshTokenHash);

    List<UserSession> findByUserIdAndIsActive(UUID userId, Boolean isActive);

    @Modifying
    @Query("""
        UPDATE UserSession s
        SET s.isActive = false, s.revokedAt = :revokedAt
        WHERE s.user.id = :userId AND s.isActive = true
    """)
    void revokeAllActiveSessionsByUserId(
            @Param("userId") UUID userId,
            @Param("revokedAt") LocalDateTime revokedAt
    );

    @Modifying
    @Query("""
        UPDATE UserSession s
        SET s.isActive = false, s.revokedAt = :revokedAt
        WHERE s.refreshTokenHash = :tokenHash
    """)
    void revokeSession(
            @Param("tokenHash") String tokenHash,
            @Param("revokedAt") LocalDateTime revokedAt
    );

    @Modifying
    @Query("DELETE FROM UserSession s WHERE s.expiresAt < :now")
    void deleteExpiredSessions(@Param("now") LocalDateTime now);

    long countByUserIdAndIsActive(UUID userId, Boolean isActive);
}
