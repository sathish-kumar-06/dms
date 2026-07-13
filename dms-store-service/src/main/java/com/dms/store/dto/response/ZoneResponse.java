package com.dms.store.dto.response;

import com.dms.store.entity.Zone;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Data @Builder
public class ZoneResponse {
    private UUID id;
    private String zoneCode;
    private String zoneName;
    private String zoneNameAr;
    private String city;
    private String country;
    private Map<String, Object> polygonCoordinates;
    private BigDecimal centerLatitude;
    private BigDecimal centerLongitude;
    private Boolean isActive;
    private int storeCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ZoneResponse from(Zone z) {
        return ZoneResponse.builder()
                .id(z.getId())
                .zoneCode(z.getZoneCode())
                .zoneName(z.getZoneName())
                .zoneNameAr(z.getZoneNameAr())
                .city(z.getCity())
                .country(z.getCountry())
                .polygonCoordinates(z.getPolygonCoordinates())
                .centerLatitude(z.getCenterLatitude())
                .centerLongitude(z.getCenterLongitude())
                .isActive(z.getIsActive())
                .storeCount(z.getStores() != null ? z.getStores().size() : 0)
                .createdAt(z.getCreatedAt())
                .updatedAt(z.getUpdatedAt())
                .build();
    }
}
