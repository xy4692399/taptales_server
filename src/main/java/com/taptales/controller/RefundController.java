package com.taptales.controller;

import com.taptales.entity.PromoOrder;
import com.taptales.entity.Refund;
import com.taptales.entity.Shop;
import com.taptales.service.PromoOrderService;
import com.taptales.service.RefundService;
import com.taptales.service.ShopService;
import com.taptales.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/refund")
public class RefundController {

    @Autowired private RefundService refundService;
    @Autowired private PromoOrderService orderService;
    @Autowired private ShopService shopService;

    // ── User endpoints ────────────────────────────────────────────────────────────

    /** 用户申请退款：POST /api/refund/apply/{orderId} body: {reason: "..."} */
    @PostMapping("/apply/{orderId}")
    public Result apply(@PathVariable Long orderId, @RequestBody(required = false) Map<String, String> body) {
        Long userId = com.taptales.util.UserContext.getUserId();
        PromoOrder order = orderService.getById(orderId);
        if (order == null) return Result.fail("订单不存在");
        if (!order.getUserId().equals(userId)) return Result.fail("非本订单");
        if (order.getStatus() != 1) return Result.fail("仅已支付订单可申请退款");
        try {
            String reason = body != null ? body.getOrDefault("reason", "") : "";
            Refund refund = refundService.apply(orderId, userId, reason);
            Map<String, Object> data = new HashMap<>();
            data.put("refundId", refund.getId());
            data.put("status", refund.getStatus());
            data.put("amount", refund.getAmount());
            return Result.ok(data);
        } catch (RuntimeException e) {
            return Result.fail(e.getMessage());
        }
    }

    /** 用户查看自己的退款申请列表 GET /api/refund/my */
    @GetMapping("/my")
    public Result myRefunds() {
        Long userId = com.taptales.util.UserContext.getUserId();
        List<Refund> refunds = refundService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Refund>()
                        .eq(Refund::getUserId, userId)
                        .orderByDesc(Refund::getCreatedAt));
        java.util.List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Refund r : refunds) {
            PromoOrder o = orderService.getById(r.getOrderId());
            Map<String, Object> item = new HashMap<>();
            item.put("refundId", r.getId());
            item.put("orderId", r.getOrderId().intValue());
            item.put("amount", r.getAmount());
            item.put("status", r.getStatus());
            item.put("reason", r.getReason());
            item.put("rejectReason", r.getRejectReason());
            item.put("createdAt", r.getCreatedAt());
            item.put("processedAt", r.getProcessedAt());
            if (o != null) {
                item.put("orderNo", o.getOrderNo());
                item.put("totalPrice", o.getTotalPrice());
                item.put("shopId", o.getShopId());
            }
            result.add(item);
        }
        return Result.ok(result);
    }

    // ── Shop owner endpoints ──────────────────────────────────────────────────────

    /** 店铺主获取本店的待处理退款列表 GET /api/refund/shop/list */
    @GetMapping("/shop/list")
    public Result shopList() {
        Long shopId = getCurrentShopId();
        if (shopId == null) return Result.fail(401, "not a shop owner");
        List<Refund> refunds = refundService.getShopPendingAndProcessing(shopId);
        java.util.List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (Refund r : refunds) {
            PromoOrder o = orderService.getById(r.getOrderId());
            Map<String, Object> item = new HashMap<>();
            item.put("refundId", r.getId());
            item.put("orderId", r.getOrderId().intValue());
            item.put("orderNo", o != null ? o.getOrderNo() : "");
            item.put("userId", r.getUserId());
            item.put("amount", r.getAmount());
            item.put("reason", r.getReason());
            item.put("status", r.getStatus());
            item.put("createdAt", r.getCreatedAt());
            item.put("approvedAt", r.getApprovedAt());
            result.add(item);
        }
        return Result.ok(result);
    }

    /** 店铺主同意退款 PUT /api/refund/approve/{refundId} */
    @PutMapping("/approve/{refundId}")
    public Result approve(@PathVariable Long refundId) {
        Long shopId = getCurrentShopId();
        if (shopId == null) return Result.fail(401, "not a shop owner");
        try {
            Refund updated = refundService.approve(refundId, shopId);
            Map<String, Object> data = new HashMap<>();
            data.put("refundId", updated.getId());
            data.put("status", updated.getStatus());
            return Result.ok(data);
        } catch (RuntimeException e) {
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            return Result.fail("退款操作失败：" + e.getMessage());
        }
    }

    /** 店铺主拒绝退款 PUT /api/refund/reject/{refundId} body: {rejectReason: "..."} */
    @PutMapping("/reject/{refundId}")
    public Result reject(@PathVariable Long refundId, @RequestBody(required = false) Map<String, String> body) {
        Long shopId = getCurrentShopId();
        if (shopId == null) return Result.fail(401, "not a shop owner");
        String reason = body != null ? body.getOrDefault("rejectReason", "") : "";
        try {
            Refund updated = refundService.reject(refundId, reason);
            return Result.ok(updated);
        } catch (RuntimeException e) {
            return Result.fail(e.getMessage());
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────────

    private Long getCurrentShopId() {
        String type = com.taptales.util.UserContext.getType();
        if (!"shopOwner".equals(type)) return null;
        Long ownerId = com.taptales.util.UserContext.getUserId();
        Shop shop = shopService.getByOwnerId(ownerId);
        return shop != null ? shop.getId() : null;
    }
}
