package com.dms.oms.service;

import com.dms.oms.client.OmsHttpClient;
import com.dms.oms.entity.OmsStatusCallback;
import com.dms.oms.enums.OrderStatus;
import com.dms.oms.kafka.producer.OmsEventProducer;
import com.dms.oms.repository.OmsStatusCallbackRepository;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OmsCallbackService Tests")
class OmsCallbackServiceTest {

    @Mock private OmsStatusCallbackRepository callbackRepository;
    @Mock private OmsHttpClient omsHttpClient;
    @Mock private OmsEventProducer eventProducer;

    @InjectMocks private OmsCallbackServiceImpl callbackService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(callbackService, "callbackPath", "/api/v1/dms/status");
        ReflectionTestUtils.setField(callbackService, "omsBaseUrl", "https://oms.example.com");
        ReflectionTestUtils.setField(callbackService, "maxAttempts", 5);
        ReflectionTestUtils.setField(callbackService, "initialBackoffSeconds", 10L);
        ReflectionTestUtils.setField(callbackService, "multiplier", 2.0);
        ReflectionTestUtils.setField(callbackService, "maxBackoffSeconds", 300L);
    }

    @Test
    @DisplayName("sendCallback - successful HTTP call marks callback as delivered")
    void sendCallback_httpSuccess_marksDelivered() {
        OmsStatusCallback saved = OmsStatusCallback.builder()
                .id(UUID.randomUUID())
                .omsOrderId("OMS-001")
                .status(OrderStatus.DELIVERED)
                .attemptCount(0)
                .maxAttempts(5)
                .isDelivered(false)
                .payload(Map.of())
                .callbackUrl("https://oms.example.com/api/v1/dms/status")
                .build();

        when(callbackRepository.save(any())).thenReturn(saved);
        when(omsHttpClient.sendCallback(anyString(), any()))
                .thenReturn(OmsHttpClient.CallbackResult.success(200, "OK"));

        callbackService.sendCallback(
                "OMS-001", UUID.randomUUID(), OrderStatus.DELIVERED, Map.of());

        ArgumentCaptor<OmsStatusCallback> captor =
                ArgumentCaptor.forClass(OmsStatusCallback.class);
        verify(callbackRepository, atLeastOnce()).save(captor.capture());

        OmsStatusCallback lastSaved = captor.getAllValues()
                .stream().reduce((a, b) -> b).orElseThrow();
        assertThat(lastSaved.getIsDelivered()).isTrue();
        assertThat(lastSaved.getAttemptCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("sendCallback - HTTP 500 schedules retry with backoff")
    void sendCallback_httpFailure_schedulesRetry() {
        OmsStatusCallback saved = OmsStatusCallback.builder()
                .id(UUID.randomUUID())
                .omsOrderId("OMS-002")
                .status(OrderStatus.IN_TRANSIT)
                .attemptCount(0)
                .maxAttempts(5)
                .isDelivered(false)
                .payload(Map.of())
                .callbackUrl("https://oms.example.com/api/v1/dms/status")
                .build();

        when(callbackRepository.save(any())).thenReturn(saved);
        when(omsHttpClient.sendCallback(anyString(), any()))
                .thenReturn(OmsHttpClient.CallbackResult.failure(500, "Internal Server Error"));

        callbackService.sendCallback(
                "OMS-002", UUID.randomUUID(), OrderStatus.IN_TRANSIT, Map.of());

        ArgumentCaptor<OmsStatusCallback> captor =
                ArgumentCaptor.forClass(OmsStatusCallback.class);
        verify(callbackRepository, atLeastOnce()).save(captor.capture());

        OmsStatusCallback lastSaved = captor.getAllValues()
                .stream().reduce((a, b) -> b).orElseThrow();
        assertThat(lastSaved.getIsDelivered()).isFalse();
        assertThat(lastSaved.getNextRetryAt()).isNotNull();

        verify(eventProducer).publishCallbackFailed(any(), any(), anyInt(), anyInt(),
                anyString(), anyInt(), anyString());
    }
}
