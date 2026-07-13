package com.dms.store.service;

import com.dms.store.dto.request.AssignStoreUserRequest;
import com.dms.store.dto.request.CreateStoreRequest;
import com.dms.store.dto.request.UpdateStoreRequest;
import com.dms.store.dto.response.StoreResponse;
import com.dms.store.dto.response.StoreUserResponse;
import com.dms.store.entity.Store;
import com.dms.store.entity.StoreUser;
import com.dms.store.entity.Zone;
import com.dms.store.enums.StoreStatus;
import com.dms.store.enums.StoreType;
import com.dms.store.exception.DuplicateResourceException;
import com.dms.store.exception.ResourceNotFoundException;
import com.dms.store.kafka.producer.StoreEventProducer;
import com.dms.store.repository.StoreRepository;
import com.dms.store.repository.StoreUserRepository;
import com.dms.store.repository.ZoneRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StoreServiceImpl implements StoreService {

    private final StoreRepository storeRepository;
    private final ZoneRepository zoneRepository;
    private final StoreUserRepository storeUserRepository;
    private final StoreEventProducer eventProducer;

    @Override
    @Transactional
    public StoreResponse createStore(CreateStoreRequest req, String createdBy) {
        if (storeRepository.existsByStoreCode(req.getStoreCode())) {
            throw new DuplicateResourceException("Store code already exists: " + req.getStoreCode());
        }

        Zone zone = zoneRepository.findById(req.getZoneId())
                .orElseThrow(() -> new ResourceNotFoundException("Zone not found: " + req.getZoneId()));

        Store store = Store.builder()
                .storeCode(req.getStoreCode().toUpperCase())
                .storeName(req.getStoreName())
                .storeNameAr(req.getStoreNameAr())
                .storeType(req.getStoreType() != null ? req.getStoreType() : StoreType.BRANCH)
                .status(StoreStatus.ACTIVE)
                .zone(zone)
                .addressLine1(req.getAddressLine1())
                .addressLine2(req.getAddressLine2())
                .city(req.getCity())
                .state(req.getState())
                .country(req.getCountry() != null ? req.getCountry() : "SA")
                .postalCode(req.getPostalCode())
                .latitude(req.getLatitude())
                .longitude(req.getLongitude())
                .primaryContactName(req.getPrimaryContactName())
                .contactPhone(req.getContactPhone())
                .contactEmail(req.getContactEmail())
                .openingTime(req.getOpeningTime())
                .closingTime(req.getClosingTime())
                .workingDays(req.getWorkingDays())
                .avgPrepTimeMinutes(req.getAvgPrepTimeMinutes())
                .maxDailyOrders(req.getMaxDailyOrders())
                .build();

        store = storeRepository.save(store);

        eventProducer.publishStoreEvent("STORE_CREATED", store.getId().toString(), Map.of(
                "storeCode", store.getStoreCode(),
                "storeName", store.getStoreName(),
                "zoneCode", zone.getZoneCode(),
                "city", store.getCity()
        ));

        log.info("Store created: {}", store.getStoreCode());
        return StoreResponse.from(store);
    }

    @Override
    @Transactional(readOnly = true)
    public StoreResponse getStoreById(UUID id) {
        return StoreResponse.from(findById(id));
    }

    @Override
    @Transactional(readOnly = true)
    public StoreResponse getStoreByCode(String code) {
        return StoreResponse.from(storeRepository.findByStoreCodeWithZone(code)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + code)));
    }

    @Override
    @Transactional(readOnly = true)
    public StoreResponse getStoreByCodePublic(String code) {
        return getStoreByCode(code);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<StoreResponse> searchStores(
            UUID zoneId, StoreStatus status, StoreType type,
            String city, String search, Pageable pageable) {
        return storeRepository.searchStores(zoneId, status, type, city, search, pageable)
                .map(StoreResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> findNearbyStores(double lat, double lon, double radiusKm) {
        if (radiusKm <= 0) {
            return List.of();
        }

        return storeRepository.findNearestActiveStores(lat, lon, Pageable.unpaged())
                .stream()
                .filter(store -> store.getLatitude() != null && store.getLongitude() != null)
                .filter(store -> haversineKm(
                        lat,
                        lon,
                        store.getLatitude().doubleValue(),
                        store.getLongitude().doubleValue()) <= radiusKm)
                .map(StoreResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> getNearestStores(double lat, double lon, int limit) {
        return storeRepository.findNearestActiveStores(lat, lon, PageRequest.of(0, limit))
                .stream()
                .map(StoreResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public StoreResponse updateStore(UUID id, UpdateStoreRequest req) {
        Store store = findById(id);

        if (StringUtils.hasText(req.getStoreName())) store.setStoreName(req.getStoreName());
        if (StringUtils.hasText(req.getStoreNameAr())) store.setStoreNameAr(req.getStoreNameAr());
        if (StringUtils.hasText(req.getAddressLine1())) store.setAddressLine1(req.getAddressLine1());
        if (StringUtils.hasText(req.getAddressLine2())) store.setAddressLine2(req.getAddressLine2());
        if (StringUtils.hasText(req.getCity())) store.setCity(req.getCity());
        if (StringUtils.hasText(req.getState())) store.setState(req.getState());
        if (StringUtils.hasText(req.getPostalCode())) store.setPostalCode(req.getPostalCode());
        if (req.getLatitude() != null) store.setLatitude(req.getLatitude());
        if (req.getLongitude() != null) store.setLongitude(req.getLongitude());
        if (StringUtils.hasText(req.getPrimaryContactName())) store.setPrimaryContactName(req.getPrimaryContactName());
        if (StringUtils.hasText(req.getContactPhone())) store.setContactPhone(req.getContactPhone());
        if (StringUtils.hasText(req.getContactEmail())) store.setContactEmail(req.getContactEmail());
        if (req.getOpeningTime() != null) store.setOpeningTime(req.getOpeningTime());
        if (req.getClosingTime() != null) store.setClosingTime(req.getClosingTime());
        if (req.getWorkingDays() != null) store.setWorkingDays(req.getWorkingDays());
        if (req.getAvgPrepTimeMinutes() != null) store.setAvgPrepTimeMinutes(req.getAvgPrepTimeMinutes());
        if (req.getMaxDailyOrders() != null) store.setMaxDailyOrders(req.getMaxDailyOrders());

        store = storeRepository.save(store);
        log.info("Store updated: {}", store.getStoreCode());
        return StoreResponse.from(store);
    }

    @Override
    @Transactional
    public void updateStoreStatus(UUID id, StoreStatus status) {
        findById(id);
        storeRepository.updateStatus(id, status);
        eventProducer.publishStoreEvent("STORE_STATUS_CHANGED", id.toString(),
                Map.of("storeId", id.toString(), "status", status.name()));
        log.info("Store {} status -> {}", id, status);
    }

    @Override
    @Transactional
    public StoreUserResponse assignUser(UUID storeId, AssignStoreUserRequest req, String assignedBy) {
        Store store = findById(storeId);

        if (storeUserRepository.existsByStoreIdAndUserId(storeId, req.getUserId())) {
            StoreUser existing = storeUserRepository
                    .findByStoreIdAndUserId(storeId, req.getUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Store user assignment not found"));
            existing.setRole(req.getRole());
            existing.setIsActive(true);
            return StoreUserResponse.from(storeUserRepository.save(existing));
        }

        StoreUser su = StoreUser.builder()
                .store(store)
                .userId(req.getUserId())
                .role(req.getRole())
                .isActive(true)
                .assignedBy(parseUuidOrNull(assignedBy))
                .build();

        su = storeUserRepository.save(su);
        log.info("User {} assigned to store {} as {}", req.getUserId(), store.getStoreCode(), req.getRole());
        return StoreUserResponse.from(su);
    }

    @Override
    @Transactional
    public void removeUser(UUID storeId, UUID userId) {
        findById(storeId);
        storeUserRepository.removeAssignment(storeId, userId);
        log.info("User {} removed from store {}", userId, storeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreUserResponse> getStoreUsers(UUID storeId) {
        findById(storeId);
        return storeUserRepository.findByStoreIdAndIsActive(storeId, true)
                .stream()
                .map(StoreUserResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreUserResponse> getStoreStaff(UUID storeId) {
        return getStoreUsers(storeId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreUserResponse> getUserStores(UUID userId) {
        return storeUserRepository.findByUserId(userId)
                .stream()
                .filter(storeUser -> Boolean.TRUE.equals(storeUser.getIsActive()))
                .map(StoreUserResponse::from)
                .toList();
    }

    private UUID parseUuidOrNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return 6371.0 * c;
    }

    private Store findById(UUID id) {
        return storeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Store not found: " + id));
    }
}
