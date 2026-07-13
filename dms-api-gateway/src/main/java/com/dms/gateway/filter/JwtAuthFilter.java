package com.dms.gateway.filter;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.*;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * GatewayFilterFactory named "JwtAuthFilter".
 * <p>
 * Applied per-route in application.yml:
 * filters:
 * - name: JwtAuthFilter
 * <p>
 * What it does:
 * 1. Extracts Bearer token from Authorization header
 * 2. Validates signature + expiry using the shared JWT secret
 * 3. On success  → injects X-User-Id, X-User-Role, X-User-Email into request headers
 * 4. On failure  → short-circuits with 401 JSON response (never reaches downstream)
 * <p>
 * Downstream services can now trust X-User-Id / X-User-Role without any JWT library.
 */
@Component
@Slf4j
public class JwtAuthFilter extends AbstractGatewayFilterFactory<JwtAuthFilter.Config> {

    @Value("${jwt.secret}")
    private String jwtSecret;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public JwtAuthFilter() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            String path = request.getURI().getPath();

            // Extract token
            String token = extractToken(request);
            if (token == null) {
                return unauthorized(exchange, "Missing or invalid Authorization header");
            }

            // Validate and parse
            Claims claims;
            try {
                claims = parseClaims(token);
            } catch (ExpiredJwtException e) {
                log.debug("Expired JWT on path {}", path);
                return unauthorized(exchange, "Token has expired");
            } catch (JwtException e) {
                log.debug("Invalid JWT on path {}: {}", path, e.getMessage());
                return unauthorized(exchange, "Invalid token");
            }

            // Inject user context headers — downstream services read these instead of JWT
            String userId = claims.getSubject();
            String role = claims.get("role", String.class);
            String email = claims.get("email", String.class);
            String tenantId = claims.get("tenant", String.class);

            ServerHttpRequest mutatedRequest = request.mutate()
                    .header("X-User-Id", userId != null ? userId : "")
                    .header("X-User-Role", role != null ? role : "")
                    .header("X-User-Email", email != null ? email : "")
                    .header("X-Tenant-Id", tenantId != null ? tenantId : "")
                    // Remove the raw token from forwarded request for security hygiene
                    // (keep it so services can still validate if they want — comment out to strip)
                    // .headers(h -> h.remove(HttpHeaders.AUTHORIZATION))
                    .build();

            log.debug("JWT valid for userId={} role={} path={}", userId, role, path);

            return chain.filter(exchange.mutate().request(mutatedRequest).build());
        };
    }

    // ── Helpers ───────────────────────────────────────────────────

    private String extractToken(ServerHttpRequest request) {
        List<String> headers = request.getHeaders().get(HttpHeaders.AUTHORIZATION);
        if (headers == null || headers.isEmpty()) return null;
        String header = headers.get(0);
        if (!header.startsWith("Bearer ")) return null;
        String token = header.substring(7).trim();
        return token.isEmpty() ? null : token;
    }

    private Claims parseClaims(String token) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes());
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = """
                {"success":false,"error":{"code":"UNAUTHORIZED","message":"%s"}}
                """.formatted(message).strip();
        DataBuffer buffer = response.bufferFactory()
                .wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    public static class Config {
        // No config fields needed — behaviour is controlled by application.yml
    }
}
