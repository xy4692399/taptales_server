package com.taptales.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taptales.entity.Redemption;

import java.util.List;
import java.util.Map;

public interface RedemptionService extends IService<Redemption> {
    Redemption redeem(Long orderId, Long userId, Long drinkId, Integer count);
    List<Redemption> getUserRedemptions(Long userId);
    List<Redemption> getShopRedemptions(Long shopId);
    List<Map<String, Object>> getLeaderboard(int limit);
    Map<String, Object> getUserRedemptionStats(Long userId);

    /**
     * 店铺订单流水：按时间范围（day/month/year）和类型（redeemed 已核销 / pending 未核销）查询。
     * redeemed: 查 redemption 记录，按 redeemedAt 过滤；
     * pending: 查 promo_order 已支付(status=1)且未核销完的订单，按 paidAt 过滤。
     */
    List<Map<String, Object>> getShopRecords(Long shopId, String period, String type);
}
