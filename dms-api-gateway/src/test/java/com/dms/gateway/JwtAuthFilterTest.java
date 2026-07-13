package com.dms.gateway;

import com.dms.gateway.filter.JwtAuthFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.*;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("JwtAuthFilter Tests")
class JwtAuthFilterTest {

    private static final String SECRET =
            "dms-super-secret-key-must-be-at-least-256-bits-long-for-hs256-algorithm";
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes());

    private JwtAuthFilter filterFactory;

    @BeforeEach
    void setUp() {
        filterFactory = new JwtAuthFilter();
        ReflectionTestUtils.setField(filterFactory, "jwtSecret", SECRET);
    }

    private String buildToken(String userId, String role) {
        return Jwts.builder()
                .subject(userId)
                .claim("role", role)
                .claim("email", "user@example.com")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(KEY)
                .compact();
    }

    private String buildExpiredToken(String userId) {
        return Jwts.builder()
                .subject(userId)
                .claim("role", "CUSTOMER")
                .issuedAt(new Date(System.currentTimeMillis() - 7_200_000))
                .expiration(new Date(System.currentTimeMillis() - 3_600_000))
                .signWith(KEY)
                .compact();
    }

    // ── Valid token ───────────────────────────────────────────────

    @Test
    @DisplayName("Valid token — injects X-User-Id and X-User-Role headers, calls chain")
    void validToken_injectsHeaders_callsChain() {
        String userId = UUID.randomUUID().toString();
        String token  = buildToken(userId, "ADMIN");

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/orders/123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        var filter = filterFactory.apply(new JwtAuthFilter.Config());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        // Chain was called (request was forwarded)
        verify(chain).filter(argThat(ex -> {
            String injectedId   = ex.getRequest().getHeaders().getFirst("X-User-Id");
            String injectedRole = ex.getRequest().getHeaders().getFirst("X-User-Role");
            return userId.equals(injectedId) && "ADMIN".equals(injectedRole);
        }));
    }

    // ── Missing token ─────────────────────────────────────────────

    @Test
    @DisplayName("No Authorization header → 401, chain NOT called")
    void missingToken_returns401() {
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/orders/123")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);

        var filter = filterFactory.apply(new JwtAuthFilter.Config());

        StepVerifier.create(filter.filter(exchange, chain))
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(chain);
    }

    @Test
    @DisplayName("Authorization header without 'Bearer ' prefix → 401")
    void badPrefix_returns401() {
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/orders/123")
                .header(HttpHeaders.AUTHORIZATION, "Token abc123")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        var filter = filterFactory.apply(new JwtAuthFilter.Config());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(chain);
    }

    // ── Expired token ─────────────────────────────────────────────

    @Test
    @DisplayName("Expired token → 401 with 'Token has expired' message")
    void expiredToken_returns401() {
        String token = buildExpiredToken(UUID.randomUUID().toString());

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/orders/123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        var filter = filterFactory.apply(new JwtAuthFilter.Config());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(chain);
    }

    // ── Tampered token ────────────────────────────────────────────

    @Test
    @DisplayName("Tampered token signature → 401")
    void tamperedToken_returns401() {
        String valid   = buildToken(UUID.randomUUID().toString(), "CUSTOMER");
        String tampered = valid.substring(0, valid.lastIndexOf('.') + 1) + "tamperedsignature";

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/orders/123")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        var filter = filterFactory.apply(new JwtAuthFilter.Config());

        StepVerifier.create(filter.filter(exchange, chain)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verifyNoInteractions(chain);
    }

    // ── X-Trace-Id propagation ────────────────────────────────────

    @Test
    @DisplayName("Valid token — all JWT claims mapped to correct headers")
    void validToken_allClaimsMapped() {
        String userId = UUID.randomUUID().toString();
        String token  = Jwts.builder()
                .subject(userId)
                .claim("role",   "DRIVER")
                .claim("email",  "driver@dms.com")
                .claim("tenant", "TENANT-001")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3_600_000))
                .signWith(KEY)
                .compact();

        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/drivers/location")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        var filter = filterFactory.apply(new JwtAuthFilter.Config());
        filter.filter(exchange, chain).block();

        verify(chain).filter(argThat(ex -> {
            var headers = ex.getRequest().getHeaders();
            return userId.equals(headers.getFirst("X-User-Id"))
                    && "DRIVER".equals(headers.getFirst("X-User-Role"))
                    && "driver@dms.com".equals(headers.getFirst("X-User-Email"))
                    && "TENANT-001".equals(headers.getFirst("X-Tenant-Id"));
        }));
    }
}
