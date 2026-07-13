package com.dms.oms.dto.response;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
public class OmsAckResponse {
    private String dmsOrderId;
    private String omsOrderId;
    private String trackingCode;
    private String status;
    private String message;
    private LocalDateTime receivedAt;
}
