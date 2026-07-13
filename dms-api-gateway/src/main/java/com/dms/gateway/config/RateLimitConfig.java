package com.dms.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.util.Objects;

@Configuration
public class RateLimitConfig {

    /**
     * IP-based rate limiting — used for public endpoints and default global limiter.
     * Falls back to "unknown" if IP can't be resolved (e.g. behind load balancer
     * without X-Forwarded-For — extend this to read that header in production).
     */
    @Bean
    @Primary
    public KeyResolver ipKeyResolver() {
        return exchange -> {
            // Read X-Forwarded-For first (set by load balancer / reverse proxy)
            String forwardedFor = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isBlank()) {
                // X-Forwarded-For can be comma-separated list; first entry is the real client IP
                return Mono.just(forwardedFor.split(",")[0].trim());
            }
            InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
            return Mono.just(remoteAddress != null
                    ? Objects.requireNonNull(remoteAddress.getAddress()).getHostAddress()
                    : "unknown");
        };
    }

    /**
     * User-based rate limiting — used for authenticated endpoints like driver location pings.
     * Uses X-User-Id injected by JwtAuthFilter, so this only works AFTER auth validation.
     * Falls back to IP if user header not present.
     */
    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
            if (userId != null && !userId.isBlank()) {
                return Mono.just("user:" + userId);
            }
            // Fallback to IP
            InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
            return Mono.just("ip:" + (remoteAddress != null
                    ? remoteAddress.getAddress().getHostAddress()
                    : "unknown"));
        };
    }
}
