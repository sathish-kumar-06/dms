package com.dms.oms.service;

import com.dms.oms.dto.request.OmsOrderRequest;
import com.dms.oms.dto.response.OmsAckResponse;
import com.dms.oms.entity.OmsIncomingOrder;
import com.dms.oms.enums.MappingStatus;
import com.dms.oms.kafka.producer.OmsEventProducer;
import com.dms.oms.repository.OmsIncomingOrderRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OmsInboundService Tests")
class OmsInboundServiceTest {

    @Mock private OmsIncomingOrderRepository incomingOrderRepository;
    @Mock private OmsEventProducer eventProducer;
    @Spy  private ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @InjectMocks private OmsInboundServiceImpl inboundService;

    private OmsOrderRequest buildRequest(String omsOrderId) {
        OmsOrderRequest req = new OmsOrderRequest();
        req.setOmsOrderId(omsOrderId);
        req.setOmsOrderRef("REF-001");
        req.setStoreCode("STR-042");

        OmsOrderRequest.CustomerDto customer = new OmsOrderRequest.CustomerDto();
        customer.setName("Ahmed Al-Rashid");
        customer.setPhone("+966501234567");
        req.setCustomer(customer);

        OmsOrderRequest.InvoiceDto invoice = new OmsOrderRequest.InvoiceDto();
        invoice.setInvoiceNumber("INV-20240101-001");
        invoice.setCurrency("SAR");
        req.setInvoice(invoice);

        OmsOrderRequest.DeliveryAddressDto address = new OmsOrderRequest.DeliveryAddressDto();
        address.setLine1("123 King Fahd Rd");
        address.setCity("Riyadh");
        address.setCountry("SA");
        req.setDeliveryAddress(address);

        OmsOrderRequest.OrderDetailsDto details = new OmsOrderRequest.OrderDetailsDto();
        details.setOrderType("STANDARD");
        details.setPaymentType("PREPAID");
        req.setOrderDetails(details);

        OmsOrderRequest.PackageDto pkg = new OmsOrderRequest.PackageDto();
        pkg.setCount(1);
        req.setPackageInfo(pkg);

        return req;
    }

    @Test
    @DisplayName("receiveOrder - new order returns RECEIVED ack with trackingCode")
    void receiveOrder_newOrder_returnsAck() {
        OmsOrderRequest request = buildRequest("OMS-001");

        when(incomingOrderRepository.existsByOmsOrderId("OMS-001")).thenReturn(false);

        OmsIncomingOrder saved = OmsIncomingOrder.builder()
                .id(UUID.randomUUID())
                .omsOrderId("OMS-001")
                .storeCode("STR-042")
                .mappingStatus(MappingStatus.PENDING)
                .build();

        when(incomingOrderRepository.save(any())).thenReturn(saved);
        doNothing().when(eventProducer).publishOrderReceived(any(), any());
        doNothing().when(incomingOrderRepository).markAsMapped(any(), any(), any());

        OmsAckResponse response = inboundService.receiveOrder(request, "192.168.1.1");

        assertThat(response.getStatus()).isEqualTo("RECEIVED");
        assertThat(response.getOmsOrderId()).isEqualTo("OMS-001");
        assertThat(response.getTrackingCode()).startsWith("STR");

        verify(eventProducer).publishOrderReceived(eq(request), any());
        verify(incomingOrderRepository).markAsMapped(any(), any(), eq(MappingStatus.MAPPED));
    }

    @Test
    @DisplayName("receiveOrder - duplicate order returns DUPLICATE ack without re-publishing")
    void receiveOrder_duplicate_returnsDuplicateAck() {
        OmsOrderRequest request = buildRequest("OMS-DUPE");

        OmsIncomingOrder existing = OmsIncomingOrder.builder()
                .id(UUID.randomUUID())
                .omsOrderId("OMS-DUPE")
                .dmsOrderId(UUID.randomUUID())
                .mappingStatus(MappingStatus.MAPPED)
                .build();

        when(incomingOrderRepository.existsByOmsOrderId("OMS-DUPE")).thenReturn(true);
        when(incomingOrderRepository.findByOmsOrderId("OMS-DUPE"))
                .thenReturn(Optional.of(existing));

        OmsAckResponse response = inboundService.receiveOrder(request, "192.168.1.1");

        assertThat(response.getStatus()).isEqualTo("DUPLICATE");
        verify(eventProducer, never()).publishOrderReceived(any(), any());
    }
}
