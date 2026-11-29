package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.taptales.entity.PromoActivity;
import com.taptales.entity.PromoOrder;
import com.taptales.entity.Redemption;
import com.taptales.entity.Refund;
import com.taptales.mapper.RefundMapper;
import com.taptales.service.PromoActivityService;
import com.taptales.service.PromoOrderService;
import com.taptales.service.RefundService;
import com.taptales.service.RedemptionService;
import com.taptales.util.WXPayUtility;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.PrivateKey;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class RefundServiceImpl extends com.baomidou.mybatisplus.extension.service.impl.ServiceImpl<RefundMapper, Refund>
        implements RefundService {

    private static final Logger log = LoggerFactory.getLogger(RefundServiceImpl.class);
    private static final AtomicLong seq = new AtomicLong(0);
    private static final MediaType JSON_TYPE = MediaType.get("application/json; charset=utf-8");

    @Autowired private PromoOrderService orderService;
    @Autowired private PromoActivityService activityService;
    @Autowired private RedemptionService redemptionService;
    @Autowired private com.taptales.config.WxPayConfig wxPayConfig;


    @Override
    @Transactional
    public Refund apply(Long orderId, Long userId, String reason) {
        PromoOrder order = orderService.getById(orderId);
        if (order == null || !order.getUserId().equals(userId)) throw new RuntimeException("订单不存在或无权操作");
        if (order.getStatus() != 1) throw new RuntimeException("仅已支付订单可申请退款");
        int redeemedCount = redemptionService.list(
                new LambdaQueryWrapper<Redemption>().eq(Redemption::getOrderId, orderId))
                .stream().mapToInt(r -> r.getCount()).sum();
        if (redeemedCount > 0) throw new RuntimeException("该订单已有核销记录，不可申请退款");
        long existing = count(new LambdaQueryWrapper<Refund>()
                .eq(Refund::getOrderId, orderId).in(Refund::getStatus, 0, 1, 3));
        if (existing > 0) throw new RuntimeException("该订单已有退款申请，请勿重复提交");
        Refund refund = new Refund();
        refund.setOrderId(orderId); refund.setUserId(userId);
        refund.setAmount(order.getTotalPrice()); refund.setStatus(0); refund.setReason(reason);
        save(refund); return refund;
    }

    @Override
    @Transactional
    public Refund approve(Long refundId, Long shopId) throws Exception {
        Refund refund = getById(refundId);
        if (refund == null) throw new RuntimeException("退款申请不存在");
        if (refund.getStatus() != 0) throw new RuntimeException("该申请无法审核（状态异常）");
        PromoOrder order = orderService.getById(refund.getOrderId());
        if (order == null) throw new RuntimeException("关联订单不存在");
        if (!order.getShopId().equals(shopId)) throw new RuntimeException("非本店铺订单");
        String outRefundNo = generateCompliantRefundNo(order.getOrderNo());
        int totalCents = order.getTotalPrice().multiply(new BigDecimal("100")).intValue();
        String reasonText = truncateForWeChat(refund.getReason(), 80);
        String notifyUrl = wxPayConfig.getNotifyUrl() + "/api/pay/refund/callback";
        // Build JSON body — appid/mchid are in HTTP headers via signature, NOT in body
        JsonObject amountObj = new JsonObject();
        amountObj.addProperty("total", totalCents);
        amountObj.addProperty("refund", totalCents);
        amountObj.addProperty("currency", "CNY");

        Map<String, Object> reqMap = new java.util.HashMap<>();
        reqMap.put("out_trade_no", order.getOrderNo());
        reqMap.put("out_refund_no", outRefundNo);
        if (reasonText != null && !reasonText.isEmpty()) {
            reqMap.put("reason", reasonText);
        }
        reqMap.put("notify_url", notifyUrl);
        reqMap.put("amount", amountObj);
        String requestBodyJson = new Gson().toJson(reqMap);
        log.info("[REFUND] initiating orderId={} outRefundNo={}", order.getId(), outRefundNo);
        log.info("[REFUND] REQUEST BODY: {}", requestBodyJson);
        try {
            PrivateKey privateKey = WXPayUtility.loadPrivateKeyFromPath(wxPayConfig.getPrivateKeyPath());
            String authHeader = WXPayUtility.buildAuthorization(
                    wxPayConfig.getMerchantId(), wxPayConfig.getCertSerialNumber(),
                    privateKey, "POST", "/v3/refund/domestic/refunds", requestBodyJson);
            OkHttpClient client = new OkHttpClient();
            Request httpRequest = new Request.Builder()
                    .url("https://api.mch.weixin.qq.com/v3/refund/domestic/refunds")
                    .addHeader("Authorization", authHeader)
                    .addHeader("Accept", "application/json")
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Wechatpay-Serial", wxPayConfig.getPublicKeyId())
                    .post(RequestBody.create(JSON_TYPE, requestBodyJson)).build();
            try (Response resp = client.newCall(httpRequest).execute()) {
                String respBody = resp.body() != null ? resp.body().string() : "";
                int statusCode = resp.code();
                if (!resp.isSuccessful() || statusCode >= 400) {
                    log.error("[REFUND] API ERROR status={} headers={}", statusCode, resp.headers());
                    log.error("[REFUND] FULL RESPONSE: {}", respBody);
                }
                JsonObject respJson = JsonParser.parseString(respBody).getAsJsonObject();
                if (respJson.has("refund_id")) refund.setWxRefundId(respJson.get("refund_id").getAsString());
                if (respJson.has("transaction_id")) refund.setWxTransactionId(respJson.get("transaction_id").getAsString());
            }
        } catch (RuntimeException e) { throw e; }
        catch (Exception e) { throw new RuntimeException("发起退款失败：" + e.getMessage(), e); }
        refund.setStatus(1); refund.setApprovedAt(LocalDateTime.now()); updateById(refund);
        return refund;
    }


    @Override @Transactional
    public Refund reject(Long refundId, String rejectReason) {
        Refund refund = getById(refundId);
        if (refund == null) throw new RuntimeException("退款申请不存在");
        if (refund.getStatus() != 0) throw new RuntimeException("仅待审核状态可拒绝");
        refund.setStatus(2); refund.setRejectReason(rejectReason); updateById(refund); return refund;
    }

    /** Handle WeChat async refund notification. */
    @Override @Transactional
    public boolean handleNotify(String outTradeNo, String refundStatus, String wxRefundId, String transactionId) {
        log.info("[REFUND-NOTIFY] outTradeNo={} status={} wxRefundId={}", outTradeNo, refundStatus, wxRefundId);
        if (outTradeNo.isEmpty()) return false;
        PromoOrder order = orderService.getOrderByNo(outTradeNo);
        if (order == null) { log.warn("[REFUND-NOTIFY] order not found", outTradeNo); return false; }
        Refund refund = getOne(new LambdaQueryWrapper<Refund>()
                .eq(Refund::getOrderId, order.getId()).eq(Refund::getStatus, 1));
        if (refund == null) { log.warn("[REFUND-NOTIFY] no APPROVED refund for orderId={}", order.getId()); return false; }
        switch (refundStatus) {
            case "SUCCESS":
                activityService.increaseRemainingTickets(order.getActivityId(), 1);
                order.setStatus(2); orderService.updateById(order);
                refund.setStatus(3);
                if (wxRefundId != null && !wxRefundId.isEmpty()) refund.setWxRefundId(wxRefundId);
                if (transactionId != null && !transactionId.isEmpty()) refund.setWxTransactionId(transactionId);
                refund.setProcessedAt(LocalDateTime.now()); updateById(refund);
                log.info("[REFUND-NOTIFY] orderId={} refunded successfully", order.getId()); return true;
            case "CLOSED":
                log.warn("[REFUND-NOTIFY] orderId={} refund closed", order.getId()); return false;
            case "PROCESSING":
                log.info("[REFUND-NOTIFY] orderId={} still processing", order.getId()); return false;
            case "FAILED": case "ABNORMAL":
                refund.setStatus(4); refund.setProcessedAt(LocalDateTime.now()); updateById(refund);
                log.warn("[REFUND-NOTIFY] orderId={} refund {} failed", order.getId(), refundStatus); return true;
            default: return false;
        }
    }

    @Override
    public List<Refund> getShopPendingAndProcessing(Long shopId) {
        List<Long> orderIds = orderService.list(
                new LambdaQueryWrapper<PromoOrder>().eq(PromoOrder::getShopId, shopId).select(PromoOrder::getId))
                .stream().map(PromoOrder::getId).collect(java.util.stream.Collectors.toList());
        if (orderIds.isEmpty()) return new ArrayList<>();
        return list(new LambdaQueryWrapper<Refund>()
                .in(Refund::getOrderId, orderIds).in(Refund::getStatus, 0, 1).orderByDesc(Refund::getCreatedAt));
    }

    private String generateCompliantRefundNo(String orderNo) {
        String tail = orderNo.length() > 8 ? orderNo.substring(orderNo.length() - 8) : orderNo;
        String uid = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return "R" + tail + System.currentTimeMillis() + "_" + uid;
    }
    private String truncateForWeChat(String s, int maxBytes) {
        if (s == null || s.isEmpty()) return "";
        byte[] b = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (b.length <= maxBytes) return s;
        try { return new String(b, 0, maxBytes, java.nio.charset.StandardCharsets.UTF_8); }
        catch (Exception e) { return new String(b, 0, Math.max(0, maxBytes-3), java.nio.charset.StandardCharsets.UTF_8); }
    }

}
