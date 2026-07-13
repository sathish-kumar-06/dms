package com.dms.dispatch.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class OfferResponseRequest {

    @NotNull
    private Boolean accepted;

    private String reason;  // rejection reason (if accepted = false)

    public boolean isAccepted() {
        return Boolean.TRUE.equals(accepted);
    }
}
