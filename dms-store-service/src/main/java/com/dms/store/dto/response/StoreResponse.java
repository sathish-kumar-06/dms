package com.dms.store.dto.response;

import com.dms.store.entity.Store;
import com.dms.store.enums.StoreStatus;
import com.dms.store.enums.StoreType;
import lombok.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.UUID;

@Data @Builder
public class StoreResponse {
    private UUID id;
    private String storeCode;
    private String storeName;
    private String storeNameAr;
    private StoreType storeType;
    private StoreStatus status;

    // Zone summary (avoid circular)
    private UUID zoneId;
    private String zoneCode;
    private String zoneName;

    // Address
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String country;
    private String postalCode;
    private BigDecimal latitude;
    private BigDecimal longitude;

    // Contact
    private String primaryContactName;
    private String contactPhone;
    private String contactEmail;

    // Operations
    private LocalTime openingTime;
    private LocalTime closingTime;
    private String[] workingDays;
    private Integer avgPrepTimeMinutes;
    private Integer maxDailyOrders;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static StoreResponse from(Store s) {
        return StoreResponse.builder()
                .id(s.getId())
                .storeCode(s.getStoreCode())
                .storeName(s.getStoreName())
                .storeNameAr(s.getStoreNameAr())
                .storeType(s.getStoreType())
                .status(s.getStatus())
                .zoneId(s.getZone() != null ? s.getZone().getId() : null)
                .zoneCode(s.getZone() != null ? s.getZone().getZoneCode() : null)
                .zoneName(s.getZone() != null ? s.getZone().getZoneName() : null)
                .addressLine1(s.getAddressLine1())
                .addressLine2(s.getAddressLine2())
                .city(s.getCity())
                .state(s.getState())
                .country(s.getCountry())
                .postalCode(s.getPostalCode())
                .latitude(s.getLatitude())
                .longitude(s.getLongitude())
                .primaryContactName(s.getPrimaryContactName())
                .contactPhone(s.getContactPhone())
                .contactEmail(s.getContactEmail())
                .openingTime(s.getOpeningTime())
                .closingTime(s.getClosingTime())
                .workingDays(s.getWorkingDays())
                .avgPrepTimeMinutes(s.getAvgPrepTimeMinutes())
                .maxDailyOrders(s.getMaxDailyOrders())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }
}
