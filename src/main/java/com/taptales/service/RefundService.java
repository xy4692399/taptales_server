package com.taptales.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taptales.entity.Refund;

import java.util.List;

public interface RefundService extends IService<Refund> {
    /** User initiates refund application. Throws on validation failure. */
    Refund apply(Long orderId, Long userId, String reason);

    /** Shop owner approves a pending refund — calls WeChat pay, returns updated refund. */
    Refund approve(Long refundId, Long shopId) throws Exception;

    /** Shop owner rejects a pending refund. */
    Refund reject(Long refundId, String rejectReason);

    /** Handle WeChat Pay refund success callback; returns true if state changed. */
    boolean handleNotify(String outTradeNo, String refundStatus, String wxRefundId, String transactionId);

    List<Refund> getShopPendingAndProcessing(Long shopId);
}
