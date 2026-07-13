package com.dms.auth.service;

import com.dms.auth.dto.request.LoginRequest;
import com.dms.auth.entity.User;
import com.dms.auth.enums.UserRole;
import com.dms.auth.exception.AuthException;
import com.dms.auth.repository.*;
import com.dms.auth.security.JwtTokenProvider;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.authentication.*;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AuthService Tests")
class AuthServiceTest {

    @Mock private AuthenticationManager authenticationManager;
    @Mock private UserRepository userRepository;
    @Mock private UserSessionRepository sessionRepository;
    @Mock private PasswordResetTokenRepository resetTokenRepository;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @Mock private StringRedisTemplate redisTemplate;
    @Mock private KafkaTemplate<String, Object> kafkaTemplate;

    @InjectMocks
    private AuthServiceImpl authService;

    private User mockUser;

    @BeforeEach
    void setUp() {
        mockUser = User.builder()
                .id(UUID.randomUUID())
                .email("test@dms.com")
                .phone("+966501234567")
                .passwordHash("$2a$hashed")
                .firstName("Test")
                .lastName("User")
                .role(UserRole.DISPATCHER)
                .isActive(true)
                .emailVerified(true)
                .build();
    }

    @Test
    @DisplayName("login - valid credentials returns AuthResponse with tokens")
    void login_validCredentials_returnsTokens() {
        LoginRequest request = new LoginRequest();
        request.setEmailOrPhone("test@dms.com");
        request.setPassword("Test@1234");

        when(userRepository.findByEmailOrPhone(anyString(), anyString()))
                .thenReturn(Optional.of(mockUser));
        when(sessionRepository.countByUserIdAndIsActive(any(), eq(true))).thenReturn(0L);
        when(jwtTokenProvider.generateAccessToken(any(), anyString(), any()))
                .thenReturn("mock.access.token");
        when(jwtTokenProvider.generateRefreshToken(any()))
                .thenReturn("mock.refresh.token");
        when(jwtTokenProvider.getRefreshTokenExpiryMs()).thenReturn(604800000L);
        when(jwtTokenProvider.getAccessTokenExpiryMs()).thenReturn(900000L);
        when(sessionRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        var result = authService.login(request, "127.0.0.1", "TestAgent");

        assertThat(result).isNotNull();
        assertThat(result.getAccessToken()).isEqualTo("mock.access.token");
        assertThat(result.getRefreshToken()).isEqualTo("mock.refresh.token");
        assertThat(result.getUser().getEmail()).isEqualTo("test@dms.com");

        verify(userRepository).updateLastLoginAt(eq(mockUser.getId()), any());
    }

    @Test
    @DisplayName("login - inactive user throws DisabledException")
    void login_inactiveUser_throwsDisabledException() {
        mockUser.setIsActive(false);

        LoginRequest request = new LoginRequest();
        request.setEmailOrPhone("test@dms.com");
        request.setPassword("Test@1234");

        when(userRepository.findByEmailOrPhone(anyString(), anyString()))
                .thenReturn(Optional.of(mockUser));

        assertThatThrownBy(() -> authService.login(request, null, null))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    @DisplayName("logout - blacklists access token in Redis")
    void logout_blacklistsAccessToken() {
        String accessToken = "valid.access.token";

        when(jwtTokenProvider.validateToken(accessToken)).thenReturn(true);
        when(jwtTokenProvider.getAccessTokenExpiryMs()).thenReturn(900000L);

        var valueOps = mock(org.springframework.data.redis.core.ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        authService.logout(accessToken, null);

        verify(valueOps).set(
                contains("jwt:blacklist:"),
                eq("revoked"),
                eq(900000L),
                any()
        );
    }
}
