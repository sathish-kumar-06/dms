package com.dms.store.service;

import com.dms.store.dto.request.CreateStoreRequest;
import com.dms.store.dto.response.StoreResponse;
import com.dms.store.entity.*;
import com.dms.store.enums.*;
import com.dms.store.exception.*;
import com.dms.store.kafka.producer.StoreEventProducer;
import com.dms.store.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("StoreService Tests")
class StoreServiceTest {

    @Mock private StoreRepository storeRepository;
    @Mock private ZoneRepository zoneRepository;
    @Mock private StoreUserRepository storeUserRepository;
    @Mock private StoreEventProducer eventProducer;

    @InjectMocks private StoreServiceImpl storeService;

    private Zone mockZone;

    @BeforeEach
    void setUp() {
        mockZone = Zone.builder()
                .id(UUID.randomUUID())
                .zoneCode("RUH-NORTH")
                .zoneName("Riyadh North")
                .city("Riyadh")
                .country("SA")
                .isActive(true)
                .build();
    }

    @Test
    @DisplayName("createStore - valid request returns StoreResponse")
    void createStore_valid_returnsResponse() {
        CreateStoreRequest req = new CreateStoreRequest();
        req.setStoreCode("STR-001");
        req.setZoneId(mockZone.getId());
        req.setStoreName("Riyadh Central Store");
        req.setAddressLine1("123 King Fahd Rd");
        req.setCity("Riyadh");

        Store saved = Store.builder()
                .id(UUID.randomUUID())
                .storeCode("STR-001")
                .zone(mockZone)
                .storeName("Riyadh Central Store")
                .addressLine1("123 King Fahd Rd")
                .city("Riyadh")
                .country("SA")
                .storeType(StoreType.RETAIL)
                .status(StoreStatus.ACTIVE)
                .avgPrepTimeMinutes(15)
                .maxDailyOrders(500)
                .openingTime(java.time.LocalTime.of(8, 0))
                .closingTime(java.time.LocalTime.of(22, 0))
                .workingDays(new String[]{"MON","TUE","WED","THU","FRI","SAT"})
                .build();

        when(storeRepository.existsByStoreCode("STR-001")).thenReturn(false);
        when(zoneRepository.findById(mockZone.getId())).thenReturn(Optional.of(mockZone));
        when(storeRepository.save(any())).thenReturn(saved);
        doNothing().when(eventProducer).publishStoreCreated(any());

        StoreResponse response = storeService.createStore(req, null);

        assertThat(response).isNotNull();
        assertThat(response.getStoreCode()).isEqualTo("STR-001");
        assertThat(response.getStatus()).isEqualTo(StoreStatus.ACTIVE);
        verify(eventProducer).publishStoreCreated(any());
    }

    @Test
    @DisplayName("createStore - duplicate store code throws DuplicateStoreException")
    void createStore_duplicateCode_throwsException() {
        CreateStoreRequest req = new CreateStoreRequest();
        req.setStoreCode("STR-DUPE");
        req.setZoneId(UUID.randomUUID());

        when(storeRepository.existsByStoreCode("STR-DUPE")).thenReturn(true);

        assertThatThrownBy(() -> storeService.createStore(req, null))
                .isInstanceOf(DuplicateStoreException.class)
                .hasMessageContaining("STR-DUPE");
    }

    @Test
    @DisplayName("getStoreById - not found throws ResourceNotFoundException")
    void getStoreById_notFound_throws() {
        UUID id = UUID.randomUUID();
        when(storeRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> storeService.getStoreById(id))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("findNearbyStores - returns stores within bounding box")
    void findNearbyStores_returnsResults() {
        Store nearby = Store.builder()
                .id(UUID.randomUUID())
                .storeCode("STR-NEAR")
                .storeName("Nearby Store")
                .zone(mockZone)
                .city("Riyadh")
                .country("SA")
                .storeType(StoreType.RETAIL)
                .status(StoreStatus.ACTIVE)
                .avgPrepTimeMinutes(15)
                .maxDailyOrders(500)
                .openingTime(java.time.LocalTime.of(8, 0))
                .closingTime(java.time.LocalTime.of(22, 0))
                .workingDays(new String[]{})
                .build();

        when(storeRepository.findNearbyStores(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of(nearby));

        var results = storeService.findNearbyStores(24.7, 46.7, 5.0);
        assertThat(results).hasSize(1);
        assertThat(results.get(0).getStoreCode()).isEqualTo("STR-NEAR");
    }
}
