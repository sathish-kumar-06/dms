package com.dms.oms.repository;

import com.dms.oms.entity.OmsIntegrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface OmsIntegrationConfigRepository extends JpaRepository<OmsIntegrationConfig, UUID> {

    Optional<OmsIntegrationConfig> findByEnvironmentAndIsActive(
            String environment, Boolean isActive);

    Optional<OmsIntegrationConfig> findByEnvironment(String environment);
}
