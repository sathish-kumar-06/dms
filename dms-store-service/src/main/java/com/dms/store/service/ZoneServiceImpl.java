package com.dms.store.service;

import com.dms.store.dto.request.*;
import com.dms.store.dto.response.ZoneResponse;
import com.dms.store.entity.Zone;
import com.dms.store.exception.*;
import com.dms.store.kafka.producer.StoreEventProducer;
import com.dms.store.repository.ZoneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class ZoneServiceImpl implements ZoneService {

    private final ZoneRepository zoneRepository;
    private final StoreEventProducer eventProducer;

    @Override
    @Transactional
    public ZoneResponse createZone(CreateZoneRequest request) {
        if (zoneRepository.existsByZoneCode(request.getZoneCode())) {
            throw new DuplicateResourceException("Zone code already exists: " + request.getZoneCode());
        }

        Zone zone = Zone.builder()
                .zoneCode(request.getZoneCode().toUpperCase())
                .zoneName(request.getZoneName())
                .zoneNameAr(request.getZoneNameAr())
                .city(request.getCity())
                .country(request.getCountry() != null ? request.getCountry() : "SA")
                .polygonCoordinates(request.getPolygonCoordinates())
                .centerLatitude(request.getCenterLatitude())
                .centerLongitude(request.getCenterLongitude())
                .isActive(true)
                .build();

        zone = zoneRepository.save(zone);
        eventProducer.publishZoneEvent("ZONE_CREATED", zone.getId().toString(),
                Map.of("zoneCode", zone.getZoneCode(), "zoneName", zone.getZoneName(),
                        "city", zone.getCity()));

        log.info("Zone created: {}", zone.getZoneCode());
        return ZoneResponse.from(zone);
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneResponse getZoneById(UUID id) {
        return ZoneResponse.from(findById(id));
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneResponse getZoneByCode(String code) {
        return ZoneResponse.from(zoneRepository.findByZoneCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Zone not found: " + code)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ZoneResponse> searchZones(String city, Boolean isActive, String search, Pageable pageable) {
        return zoneRepository.searchZones(city, isActive, search, pageable).map(ZoneResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ZoneResponse> getAllActiveZones() {
        return zoneRepository.findByIsActive(true).stream().map(ZoneResponse::from).toList();
    }

    @Override
    @Transactional
    public ZoneResponse updateZone(UUID id, UpdateZoneRequest request) {
        Zone zone = findById(id);

        if (StringUtils.hasText(request.getZoneName()))   zone.setZoneName(request.getZoneName());
        if (StringUtils.hasText(request.getZoneNameAr())) zone.setZoneNameAr(request.getZoneNameAr());
        if (StringUtils.hasText(request.getCity()))       zone.setCity(request.getCity());
        if (StringUtils.hasText(request.getCountry()))    zone.setCountry(request.getCountry());
        if (request.getPolygonCoordinates() != null)      zone.setPolygonCoordinates(request.getPolygonCoordinates());
        if (request.getCenterLatitude()  != null)         zone.setCenterLatitude(request.getCenterLatitude());
        if (request.getCenterLongitude() != null)         zone.setCenterLongitude(request.getCenterLongitude());

        zone = zoneRepository.save(zone);
        log.info("Zone updated: {}", zone.getZoneCode());
        return ZoneResponse.from(zone);
    }

    @Override
    @Transactional
    public void setZoneActive(UUID id, boolean active) {
        findById(id);
        zoneRepository.updateActiveStatus(id, active);
        log.info("Zone {} set active={}", id, active);
    }

    private Zone findById(UUID id) {
        return zoneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Zone not found: " + id));
    }
}
