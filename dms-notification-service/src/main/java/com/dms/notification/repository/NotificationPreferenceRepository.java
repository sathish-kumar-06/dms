package com.dms.notification.repository;

import com.dms.notification.entity.NotificationPreference;
import com.dms.notification.enums.RecipientType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference, UUID> {
    Optional<NotificationPreference> findByRecipientIdAndRecipientType(UUID recipientId, RecipientType type);
}
