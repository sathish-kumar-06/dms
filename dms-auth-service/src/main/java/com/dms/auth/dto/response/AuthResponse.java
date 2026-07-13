package com.dms.auth.dto.response;

import com.dms.auth.enums.UserRole;
import lombok.*;

@Data
@Builder
public class AuthResponse {

    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long accessTokenExpiresIn;
    private UserInfo user;

    @Data
    @Builder
    public static class UserInfo {
        private String id;
        private String email;
        private String phone;
        private String firstName;
        private String lastName;
        private String fullName;
        private UserRole role;
        private String preferredLanguage;
        private String profilePhotoUrl;
    }

    public static AuthResponse of(
            String accessToken,
            String refreshToken,
            long expiresIn,
            com.dms.auth.entity.User user
    ) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .accessTokenExpiresIn(expiresIn)
                .user(UserInfo.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .fullName(user.getFullName())
                        .role(user.getRole())
                        .preferredLanguage(user.getPreferredLanguage())
                        .profilePhotoUrl(user.getProfilePhotoUrl())
                        .build())
                .build();
    }
}
