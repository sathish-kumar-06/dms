package com.dms.store.dto.response;

import com.dms.store.entity.StoreUser;
import com.dms.store.enums.StoreUserRole;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
public class StoreUserResponse {
    private UUID id;
    private UUID storeId;
    private String storeCode;
    private UUID userId;
    private StoreUserRole role;
    private Boolean isActive;
    private LocalDateTime assignedAt;

    public static StoreUserResponse from(StoreUser su) {
        return StoreUserResponse.builder()
                .id(su.getId())
                .storeId(su.getStore().getId())
                .storeCode(su.getStore().getStoreCode())
                .userId(su.getUserId())
                .role(su.getRole())
                .isActive(su.getIsActive())
                .assignedAt(su.getAssignedAt())
                .build();
    }
}
