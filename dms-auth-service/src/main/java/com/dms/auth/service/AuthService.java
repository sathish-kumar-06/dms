package com.dms.auth.service;

import com.dms.auth.dto.request.*;
import com.dms.auth.dto.response.AuthResponse;

public interface AuthService {

    AuthResponse login(LoginRequest request, String ipAddress, String userAgent);

    AuthResponse refreshToken(RefreshTokenRequest request);

    void logout(String accessToken, String refreshToken);

    void forgotPassword(ForgotPasswordRequest request);

    void resetPassword(ResetPasswordRequest request);

    void changePassword(String userId, ChangePasswordRequest request);
}
