package com.dms.driver.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data @Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class LiveLocationResponse {
    private UUID driverId;
    private String driverCode;
    private String driverName;
    private BigDecimal latitude;
    private BigDecimal longitude;
    private BigDecimal speedKmh;
    private BigDecimal heading;
    private UUID orderId;
    private String updatedAt;
    private Boolean isOnline;
}
