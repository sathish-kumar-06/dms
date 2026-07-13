package com.dms.auth.service;

import com.dms.auth.dto.request.*;
import com.dms.auth.dto.response.UserResponse;
import com.dms.auth.entity.User;
import com.dms.auth.enums.UserRole;
import com.dms.auth.exception.*;
import com.dms.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    // ── Create User ───────────────────────────────────────────────

    @Override
    @Transactional
    public UserResponse createUser(CreateUserRequest request, String createdBy) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateResourceException("Email already registered: " + request.getEmail());
        }
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new DuplicateResourceException("Phone already registered: " + request.getPhone());
        }

        User user = User.builder()
                .email(request.getEmail().toLowerCase())
                .phone(request.getPhone())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .role(request.getRole())
                .preferredLanguage(request.getPreferredLanguage())
                .isActive(true)
                .emailVerified(false)
                .createdBy(createdBy != null ? UUID.fromString(createdBy) : null)
                .build();

        user = userRepository.save(user);

        publishEvent("USER_CREATED", Map.of(
                "userId", user.getId().toString(),
                "email", user.getEmail(),
                "role", user.getRole().name(),
                "createdBy", createdBy != null ? createdBy : "system"
        ));

        log.info("User created: {} with role: {}", user.getEmail(), user.getRole());
        return UserResponse.from(user);
    }

    // ── Get User ──────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID userId) {
        return UserResponse.from(findUserById(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
        return UserResponse.from(user);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String userId) {
        return UserResponse.from(findUserById(UUID.fromString(userId)));
    }

    // ── List Users ────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Page<UserResponse> getUsers(
            UserRole role, Boolean isActive, String search, Pageable pageable) {

        Page<User> users = userRepository.searchUsers(role, isActive, search, pageable);
        return users.map(UserResponse::from);
    }

    // ── Update User ───────────────────────────────────────────────

    @Override
    @Transactional
    public UserResponse updateUser(UUID userId, UpdateUserRequest request) {
        User user = findUserById(userId);

        if (StringUtils.hasText(request.getFirstName())) {
            user.setFirstName(request.getFirstName());
        }
        if (StringUtils.hasText(request.getLastName())) {
            user.setLastName(request.getLastName());
        }
        if (StringUtils.hasText(request.getPhone())) {
            if (!request.getPhone().equals(user.getPhone())
                    && userRepository.existsByPhone(request.getPhone())) {
                throw new DuplicateResourceException("Phone already in use: " + request.getPhone());
            }
            user.setPhone(request.getPhone());
        }
        if (StringUtils.hasText(request.getProfilePhotoUrl())) {
            user.setProfilePhotoUrl(request.getProfilePhotoUrl());
        }
        if (StringUtils.hasText(request.getPreferredLanguage())) {
            user.setPreferredLanguage(request.getPreferredLanguage());
        }

        user = userRepository.save(user);
        log.info("User updated: {}", userId);
        return UserResponse.from(user);
    }

    // ── Status & Role Management ──────────────────────────────────

    @Override
    @Transactional
    public void updateUserStatus(UUID userId, boolean isActive) {
        findUserById(userId); // validate exists
        userRepository.updateActiveStatus(userId, isActive);

        publishEvent("USER_STATUS_CHANGED", Map.of(
                "userId", userId.toString(),
                "isActive", isActive
        ));

        log.info("User {} status changed to: {}", userId, isActive);
    }

    @Override
    @Transactional
    public void updateUserRole(UUID userId, UserRole newRole) {
        User user = findUserById(userId);
        UserRole oldRole = user.getRole();
        user.setRole(newRole);
        userRepository.save(user);

        publishEvent("USER_ROLE_CHANGED", Map.of(
                "userId", userId.toString(),
                "oldRole", oldRole.name(),
                "newRole", newRole.name()
        ));

        log.info("User {} role changed from {} to {}", userId, oldRole, newRole);
    }

    // ── Internal Helpers ──────────────────────────────────────────

    private User findUserById(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }

    private void publishEvent(String eventType, Map<String, Object> data) {
        try {
            Map<String, Object> event = new HashMap<>(data);
            event.put("eventId", UUID.randomUUID().toString());
            event.put("eventType", "dms.auth." + eventType.toLowerCase());
            event.put("source", "auth-service");
            event.put("occurredAt", LocalDateTime.now().toString());
            kafkaTemplate.send("dms.auth.user.events", event);
        } catch (Exception e) {
            log.warn("Failed to publish event {}: {}", eventType, e.getMessage());
        }
    }
}
