package com.dms.auth.service;

import com.dms.auth.dto.request.*;
import com.dms.auth.dto.response.AuthResponse;
import com.dms.auth.entity.*;
import com.dms.auth.exception.*;
import com.dms.auth.repository.*;
import com.dms.auth.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redisTemplate;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${app.password-reset.token-expiry-minutes}")
    private int resetTokenExpiryMinutes;

    @Value("${app.kafka.topics.user-events}")
    private String userEventsTopic;

    private static final String JWT_BLACKLIST_PREFIX = "jwt:blacklist:";
    private static final int MAX_ACTIVE_SESSIONS = 5;

    // ── Login ─────────────────────────────────────────────────────

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, String ipAddress, String userAgent) {
        // Authenticate credentials
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmailOrPhone(),
                        request.getPassword()
                )
        );

        User user = userRepository.findByEmailOrPhone(
                request.getEmailOrPhone(), request.getEmailOrPhone()
        ).orElseThrow(() -> new AuthException("User not found"));

        if (!user.getIsActive()) {
            throw new DisabledException("Account is disabled");
        }

        // Enforce max concurrent sessions — revoke oldest if exceeded
        long activeSessions = sessionRepository.countByUserIdAndIsActive(user.getId(), true);
        if (activeSessions >= MAX_ACTIVE_SESSIONS) {
            sessionRepository.revokeAllActiveSessionsByUserId(user.getId(), LocalDateTime.now());
        }

        // Generate tokens
        String accessToken  = jwtTokenProvider.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getId());
        String tokenHash    = hashToken(refreshToken);

        // Persist session
        UserSession session = UserSession.builder()
                .user(user)
                .refreshTokenHash(tokenHash)
                .deviceType(request.getDeviceType())
                .deviceOs(request.getDeviceOs())
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .isActive(true)
                .expiresAt(LocalDateTime.now().plusSeconds(
                        jwtTokenProvider.getRefreshTokenExpiryMs() / 1000))
                .build();
        sessionRepository.save(session);

        // Update last login
        userRepository.updateLastLoginAt(user.getId(), LocalDateTime.now());

        // Publish event
        publishEvent("USER_LOGIN", Map.of(
                "userId", user.getId().toString(),
                "email", user.getEmail(),
                "ipAddress", ipAddress != null ? ipAddress : "unknown"
        ));

        log.info("User logged in: {} from IP: {}", user.getEmail(), ipAddress);
        return AuthResponse.of(accessToken, refreshToken,
                jwtTokenProvider.getAccessTokenExpiryMs() / 1000, user);
    }

    // ── Refresh Token ─────────────────────────────────────────────

    @Override
    @Transactional
    public AuthResponse refreshToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        if (!jwtTokenProvider.validateToken(refreshToken)
                || !jwtTokenProvider.isRefreshToken(refreshToken)) {
            throw new AuthException("Invalid refresh token");
        }

        String tokenHash = hashToken(refreshToken);
        UserSession session = sessionRepository.findByRefreshTokenHash(tokenHash)
                .orElseThrow(() -> new AuthException("Session not found"));

        if (!session.getIsActive() || session.isExpired()) {
            throw new AuthException("Session expired. Please login again.");
        }

        User user = session.getUser();
        if (!user.getIsActive()) {
            throw new DisabledException("Account is disabled");
        }

        // Rotate tokens
        String newAccessToken  = jwtTokenProvider.generateAccessToken(user.getId(), user.getEmail(), user.getRole());
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(user.getId());
        String newTokenHash    = hashToken(newRefreshToken);

        // Revoke old session and create new one
        session.setIsActive(false);
        session.setRevokedAt(LocalDateTime.now());
        sessionRepository.save(session);

        UserSession newSession = UserSession.builder()
                .user(user)
                .refreshTokenHash(newTokenHash)
                .deviceType(session.getDeviceType())
                .deviceOs(session.getDeviceOs())
                .ipAddress(session.getIpAddress())
                .userAgent(session.getUserAgent())
                .isActive(true)
                .expiresAt(LocalDateTime.now().plusSeconds(
                        jwtTokenProvider.getRefreshTokenExpiryMs() / 1000))
                .build();
        sessionRepository.save(newSession);

        return AuthResponse.of(newAccessToken, newRefreshToken,
                jwtTokenProvider.getAccessTokenExpiryMs() / 1000, user);
    }

    // ── Logout ────────────────────────────────────────────────────

    @Override
    @Transactional
    public void logout(String accessToken, String refreshToken) {
        // Blacklist access token in Redis until it expires naturally
        if (accessToken != null && jwtTokenProvider.validateToken(accessToken)) {
            long expiryMs = jwtTokenProvider.getAccessTokenExpiryMs();
            redisTemplate.opsForValue().set(
                    JWT_BLACKLIST_PREFIX + accessToken,
                    "revoked",
                    expiryMs, TimeUnit.MILLISECONDS
            );
        }

        // Revoke refresh token session
        if (refreshToken != null) {
            String tokenHash = hashToken(refreshToken);
            sessionRepository.revokeSession(tokenHash, LocalDateTime.now());
        }

        log.info("User logged out");
    }

    // ── Forgot Password ───────────────────────────────────────────

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        // Always return success — never reveal if email exists (security)
        userRepository.findByEmail(request.getEmail()).ifPresent(user -> {
            // Invalidate any existing tokens
            resetTokenRepository.invalidateAllForUser(user.getId());

            // Generate secure random token
            String rawToken = UUID.randomUUID().toString() + UUID.randomUUID();
            String tokenHash = hashToken(rawToken);

            PasswordResetToken resetToken = PasswordResetToken.builder()
                    .user(user)
                    .tokenHash(tokenHash)
                    .expiresAt(LocalDateTime.now().plusMinutes(resetTokenExpiryMinutes))
                    .build();
            resetTokenRepository.save(resetToken);

            // Publish event for notification service to send the email
            publishEvent("PASSWORD_RESET_REQUESTED", Map.of(
                    "userId", user.getId().toString(),
                    "email", user.getEmail(),
                    "resetToken", rawToken,
                    "expiresInMinutes", resetTokenExpiryMinutes
            ));

            log.info("Password reset token generated for: {}", user.getEmail());
        });
    }

    // ── Reset Password ────────────────────────────────────────────

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AuthException("Passwords do not match");
        }

        String tokenHash = hashToken(request.getToken());
        PasswordResetToken resetToken = resetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new AuthException("Invalid or expired reset token"));

        if (!resetToken.isValid()) {
            throw new AuthException("Reset token has expired or already been used");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordChangedAt(LocalDateTime.now());
        userRepository.save(user);

        // Mark token as used
        resetToken.setIsUsed(true);
        resetToken.setUsedAt(LocalDateTime.now());
        resetTokenRepository.save(resetToken);

        // Revoke all active sessions — force re-login everywhere
        sessionRepository.revokeAllActiveSessionsByUserId(user.getId(), LocalDateTime.now());

        publishEvent("PASSWORD_RESET_COMPLETED", Map.of(
                "userId", user.getId().toString(),
                "email", user.getEmail()
        ));

        log.info("Password reset completed for user: {}", user.getEmail());
    }

    // ── Change Password ───────────────────────────────────────────

    @Override
    @Transactional
    public void changePassword(String userId, ChangePasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new AuthException("Passwords do not match");
        }

        User user = userRepository.findById(UUID.fromString(userId))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new AuthException("Current password is incorrect");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new AuthException("New password must be different from current password");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setPasswordChangedAt(LocalDateTime.now());
        userRepository.save(user);

        publishEvent("PASSWORD_CHANGED", Map.of(
                "userId", user.getId().toString(),
                "email", user.getEmail()
        ));

        log.info("Password changed for user: {}", user.getId());
    }

    // ── Helpers ───────────────────────────────────────────────────

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            throw new RuntimeException("Error hashing token", e);
        }
    }

    private void publishEvent(String eventType, Map<String, Object> data) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("eventId", UUID.randomUUID().toString());
            event.put("eventType", "dms.auth." + eventType.toLowerCase());
            event.put("source", "auth-service");
            event.put("occurredAt", LocalDateTime.now().toString());
            event.putAll(data);
            kafkaTemplate.send(userEventsTopic, event);
        } catch (Exception e) {
            log.warn("Failed to publish Kafka event: {}", e.getMessage());
        }
    }
}
