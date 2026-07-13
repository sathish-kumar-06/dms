package com.dms.oms.service;

import com.dms.oms.dto.request.OmsOrderCancelRequest;
import com.dms.oms.dto.request.OmsOrderRequest;
import com.dms.oms.dto.response.OmsAckResponse;

public interface OmsInboundService {
    OmsAckResponse receiveOrder(OmsOrderRequest request, String sourceIp);
    void cancelOrder(OmsOrderCancelRequest request);
}
