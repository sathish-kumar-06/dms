package com.dms.tracking.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.cache.*;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.*;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.socket.config.annotation.*;
import java.io.IOException;
import java.time.Duration;
import java.util.List;

import java.util.List;
// Reads X-User-Id and X-User-Role injected by the API Gateway.
// No JWT library needed — gateway already validated the token.
@Component
class GatewayHeaderAuthFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req,
                                    HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        // Reject requests not coming through the gateway
        String src = req.getHeader("X-Gateway-Source");
        if (!"dms-gateway".equals(src)) {
            res.setStatus(403);
            res.setContentType("application/json");
            res.getWriter().write(
                    "{\"success\":false,\"error\":{\"code\":\"FORBIDDEN\","
                            + "\"message\":\"Direct access not allowed\"}}");
            return;
        }

        // Read user context injected by the gateway
        String userId = req.getHeader("X-User-Id");
        String role = req.getHeader("X-User-Role");

        if (userId != null && !userId.isBlank()) {
            var auth = new UsernamePasswordAuthenticationToken(
                    userId,
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + role))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        chain.doFilter(req, res);
    }
}

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig {

    private final GatewayHeaderAuthFilter filter;

    SecurityConfig(GatewayHeaderAuthFilter f) {
        this.filter = f;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(
                                "/actuator/health",
                                "/api-docs/**",
                                "/swagger-ui/**"
                        ).permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> {
                            res.setStatus(401);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"success\":false,\"error\":{\"code\":\"UNAUTHORIZED\"}}");
                        }))
                .addFilterBefore(filter,
                        UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}

// ── WebSocket / STOMP ─────────────────────────────────────────────────────────
@Configuration
@EnableWebSocketMessageBroker
class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/tracking")
                .setAllowedOriginPatterns("*")
                .withSockJS();
    }
}

// ── Kafka topics ──────────────────────────────────────────────────────────────
@Configuration
class KafkaTopicConfig {
    @Bean public NewTopic trackingEvents() {
        return TopicBuilder.name("dms.tracking.events").partitions(10).replicas(1).build();
    }
}

// ── Redis cache ───────────────────────────────────────────────────────────────
@Configuration
class CacheConfig {
    @Bean
    public CacheManager cacheManager(RedisConnectionFactory factory) {
        RedisCacheConfiguration cfg = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(10))
                .serializeValuesWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new GenericJackson2JsonRedisSerializer()));
        return RedisCacheManager.builder(factory).cacheDefaults(cfg).build();
    }
    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule())
                .configure(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
    }
}

// ── OpenAPI ───────────────────────────────────────────────────────────────────
@Configuration
@OpenAPIDefinition(
    info = @Info(title = "DMS Tracking Service API", version = "v1.0",
                 description = "Real-time order tracking, ETA, and event timeline"),
    servers = @Server(url = "/api/v1")
)
@SecurityScheme(name = "Bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class OpenApiConfig {}
