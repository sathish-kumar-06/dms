package com.dms.oms.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "oms_integration_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OmsIntegrationConfig {

    @Id
    @UuidGenerator
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 20)
    private String environment;

    @Column(name = "oms_base_url", nullable = false, length = 500)
    private String omsBaseUrl;

    @Column(name = "callback_url", nullable = false, length = 500)
    private String callbackUrl;

    @Column(name = "auth_type", nullable = false, length = 30)
    @Builder.Default
    private String authType = "API_KEY";

    @Column(name = "api_key_encrypted", columnDefinition = "TEXT")
    private String apiKeyEncrypted;

    @Column(name = "timeout_seconds", nullable = false)
    @Builder.Default
    private Integer timeoutSeconds = 30;

    @Column(name = "retry_max_attempts", nullable = false)
    @Builder.Default
    private Integer retryMaxAttempts = 5;

    @Column(name = "retry_backoff_seconds", nullable = false)
    @Builder.Default
    private Integer retryBackoffSeconds = 10;

    @Column(name = "whitelisted_ips")
    private String[] whitelistedIps;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
