package com.taptales.controller;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.taptales.config.WxPayConfig;
import com.taptales.entity.PromoOrder;
import com.taptales.service.PromoOrderService;
import com.taptales.service.RefundService;
import com.taptales.util.WXPayUtility;
import okhttp3.Headers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/pay")
public class PayNotifyController {

    private static final Logger log = LoggerFactory.getLogger(PayNotifyController.class);
    private static final Gson gson = new GsonBuilder().disableHtmlEscaping().create();

    @Autowired
    private PromoOrderService orderService;
    @Autowired
    private RefundService refundService;
    @Autowired
    private WxPayConfig wxPayConfig;

    /** Payment success notify — existing flow (unchanged). */
    @PostMapping("/notify")
    public Map<String, String> notify(
            @RequestHeader(value = "Wechatpay-Signature", required = false) String signature,
            @RequestHeader(value = "Wechatpay-Timestamp", required = false) String timestamp,
            @RequestHeader(value = "Wechatpay-Nonce", required = false) String nonce,
            @RequestHeader(value = "Wechatpay-Serial", required = false) String serial,
            @RequestBody String body) {

        log.info("========== [WX-NOTIFY] RAW ==========");
        log.info("[WX-NOTIFY] timestamp={} nonce={}", timestamp, nonce);
        log.info("[WX-NOTIFY] body len={}", body == null ? 0 : body.length());

        Headers headers = buildHeaders(signature, timestamp, nonce, serial);
        try {
            WXPayUtility.Notification notification = WXPayUtility.parseNotification(
                    wxPayConfig.getApiV3Key(), wxPayConfig.getPublicKeyId(),
                    WXPayUtility.loadPublicKeyFromPath(wxPayConfig.getPublicKeyPath()),
                    headers, body);

            Map<String, Object> tx = gson.fromJson(notification.getPlaintext(), Map.class);
            log.info("[WX-NOTIFY] eventType={} decrypted={}", notification.getEventType(), tx);

            if ("TRANSACTION.SUCCESS".equals(notification.getEventType())) {
                String outTradeNo = String.valueOf(tx.getOrDefault("out_trade_no", ""));
                PromoOrder order = orderService.getOrderByNo(outTradeNo);
                if (order != null && order.getStatus() == 0) {
                    orderService.payOrder(order.getId());
                    log.info("[WX-NOTIFY] orderId={} marked PAID", outTradeNo);
                }
            }
            return okMap();
        } catch (IllegalArgumentException e) {
            log.error("[WX-NOTIFY] INVALID: {}", e.getMessage());
            return failMap(e.getMessage());
        } catch (Exception e) {
            log.error("[WX-NOTIFY] ERROR: {}", e.getMessage(), e);
            return failMap(e.getMessage());
        }
    }

    /** Refund async notify — parse WeChat event, extract key fields, delegate to RefundService. */
    @PostMapping("/refund/callback")
    public Map<String, String> refundNotify(
            @RequestHeader(value = "Wechatpay-Signature", required = false) String signature,
            @RequestHeader(value = "Wechatpay-Timestamp", required = false) String timestamp,
            @RequestHeader(value = "Wechatpay-Nonce", required = false) String nonce,
            @RequestHeader(value = "Wechatpay-Serial", required = false) String serial,
            @RequestBody String body) {

        log.info("========== [WX-REFUND-NOTIFY] ==========");
        log.info("[WX-REFUND-NOTIFY] timestamp={} nonce={}", timestamp, nonce);
        log.info("[WX-REFUND-NOTIFY] body len={}", body == null ? 0 : body.length());

        Headers headers = buildHeaders(signature, timestamp, nonce, serial);
        try {
            WXPayUtility.Notification notification = WXPayUtility.parseNotification(
                    wxPayConfig.getApiV3Key(), wxPayConfig.getPublicKeyId(),
                    WXPayUtility.loadPublicKeyFromPath(wxPayConfig.getPublicKeyPath()),
                    headers, body);

            Map<String, Object> plain = gson.fromJson(notification.getPlaintext(), Map.class);
            log.info("[WX-REFUND-NOTIFY] eventType={} plain={}", notification.getEventType(), plain);

            // Extract fields WeChat always includes in refund callbacks
            String outTradeNo   = String.valueOf(plain.getOrDefault("out_trade_no",   ""));
            String refundStatus = String.valueOf(plain.getOrDefault("refund_status",  ""));
            String wxRefundId   = String.valueOf(plain.getOrDefault("refund_id",      ""));  // WeChat's own refund ID
            String transactionId = String.valueOf(plain.getOrDefault("transaction_id", "")); // original payment txn id

            log.info("[WX-REFUND-NOTIFY] outTradeNo={} status={} wxRefundId={} transactionId={}",
                    outTradeNo, refundStatus, wxRefundId, transactionId);

            // Delegate to service — pass all 4 fields for proper matching
            refundService.handleNotify(outTradeNo, refundStatus, wxRefundId, transactionId);
            return okMap();
        } catch (IllegalArgumentException e) {
            log.error("[WX-REFUND-NOTIFY] SIGNATURE_FAIL: {}", e.getMessage());
            return failMap(e.getMessage());
        } catch (Exception e) {
            log.error("[WX-REFUND-NOTIFY] ERROR: {}", e.getMessage(), e);
            return failMap(e.getMessage());
        }
    }

    // ── helpers ───────────────────────────────────────────────────────────────────

    private Headers buildHeaders(String sig, String ts, String n, String serial) {
        Headers.Builder hb = new Headers.Builder();
        if (sig != null)    hb.add("Wechatpay-Signature", sig);
        if (ts != null)     hb.add("Wechatpay-Timestamp", ts);
        if (n != null)      hb.add("Wechatpay-Nonce", n);
        if (serial != null) hb.add("Wechatpay-Serial", serial);
        return hb.build();
    }

    private Map<String, String> okMap() {
        Map<String, String> r = new HashMap<>();
        r.put("code", "SUCCESS");
        r.put("message", "success");
        return r;
    }

    private Map<String, String> failMap(String msg) {
        Map<String, String> r = new HashMap<>();
        r.put("code", "FAIL");
        r.put("message", msg != null ? msg : "unknown error");
        return r;
    }
}
