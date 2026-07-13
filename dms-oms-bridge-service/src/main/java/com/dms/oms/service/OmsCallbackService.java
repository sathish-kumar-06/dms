package com.dms.oms.service;

import com.dms.oms.dto.response.CallbackResponse;
import com.dms.oms.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.UUID;

public interface OmsCallbackService {

    void sendCallback(String omsOrderId, UUID dmsOrderId,
                      OrderStatus status, Map<String, Object> payload);

    void retryCallback(UUID callbackId);

    Page<CallbackResponse> getPendingCallbacks(Pageable pageable);

    Page<CallbackResponse> getCallbackLogs(String omsOrderId, Pageable pageable);
}
