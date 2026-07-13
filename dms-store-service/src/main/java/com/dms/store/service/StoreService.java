package com.dms.store.service;

import com.dms.store.dto.request.AssignStoreUserRequest;
import com.dms.store.dto.request.CreateStoreRequest;
import com.dms.store.dto.request.UpdateStoreRequest;
import com.dms.store.dto.response.StoreResponse;
import com.dms.store.dto.response.StoreUserResponse;
import com.dms.store.enums.StoreStatus;
import com.dms.store.enums.StoreType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface StoreService {
    StoreResponse createStore(CreateStoreRequest request, String createdBy);

    default StoreResponse createStore(CreateStoreRequest request) {
        return createStore(request, null);
    }

    StoreResponse getStoreById(UUID id);

    StoreResponse getStoreByCode(String code);

    Page<StoreResponse> searchStores(UUID zoneId, StoreStatus status, StoreType type, String city, String search, Pageable pageable);

    StoreResponse updateStore(UUID id, UpdateStoreRequest request);

    void updateStoreStatus(UUID id, StoreStatus status);

    // Staff management
    StoreUserResponse assignUser(UUID storeId, AssignStoreUserRequest request, String assignedBy);

    void removeUser(UUID storeId, UUID userId);

    List<StoreUserResponse> getStoreUsers(UUID storeId);

    default List<StoreUserResponse> getStoreStaff(UUID storeId) {
        return getStoreUsers(storeId);
    }

    List<StoreUserResponse> getUserStores(UUID userId);

    // Cross-service lookup used by Order/Driver service
    StoreResponse getStoreByCodePublic(String code);

    List<StoreResponse> findNearbyStores(double lat, double lon, double radiusKm);

    List<StoreResponse> getNearestStores(double lat, double lon, int limit);
}
