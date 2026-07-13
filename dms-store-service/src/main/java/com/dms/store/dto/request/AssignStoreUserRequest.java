package com.dms.store.dto.request;

import com.dms.store.enums.StoreUserRole;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.UUID;

@Data
public class AssignStoreUserRequest {
    @NotNull(message = "User ID is required")
    private UUID userId;
    @NotNull(message = "Role is required")
    private StoreUserRole role;
}
