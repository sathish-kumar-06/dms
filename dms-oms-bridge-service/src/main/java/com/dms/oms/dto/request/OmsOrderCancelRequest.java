package com.dms.oms.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OmsOrderCancelRequest {

    @NotBlank(message = "OMS order ID is required")
    private String omsOrderId;

    @NotBlank(message = "Cancellation reason is required")
    private String cancellationReason;

    private String cancellationNotes;
    private String cancelledBy;
}
