package com.dms.store.service;

import com.dms.store.dto.request.*;
import com.dms.store.dto.response.ZoneResponse;
import org.springframework.data.domain.*;
import java.util.List;
import java.util.UUID;

public interface ZoneService {
    ZoneResponse createZone(CreateZoneRequest request);
    ZoneResponse getZoneById(UUID id);
    ZoneResponse getZoneByCode(String code);
    Page<ZoneResponse> searchZones(String city, Boolean isActive, String search, Pageable pageable);
    List<ZoneResponse> getAllActiveZones();
    ZoneResponse updateZone(UUID id, UpdateZoneRequest request);
    void setZoneActive(UUID id, boolean active);
}
