package com.dms.auth.service;

import com.dms.auth.dto.request.*;
import com.dms.auth.dto.response.UserResponse;
import com.dms.auth.enums.UserRole;
import org.springframework.data.domain.*;

import java.util.UUID;

public interface UserService {

    UserResponse createUser(CreateUserRequest request, String createdBy);

    UserResponse getUserById(UUID userId);

    UserResponse getUserByEmail(String email);

    Page<UserResponse> getUsers(UserRole role, Boolean isActive, String search, Pageable pageable);

    UserResponse updateUser(UUID userId, UpdateUserRequest request);

    void updateUserStatus(UUID userId, boolean isActive);

    void updateUserRole(UUID userId, UserRole newRole);

    UserResponse getCurrentUser(String userId);
}
