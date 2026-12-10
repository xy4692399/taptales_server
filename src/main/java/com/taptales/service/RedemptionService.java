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
     * 店铺订单流水：按时间范围和类型查询。
     * period: day(今日) / month(月) / year(年)
     * offset: 0=当前周期，负数=过去（month/year 支持查看任意历史月/年，day 忽略 offset）
     * type: redeemed(已核销) / pending(未核销)
     */
    List<Map<String, Object>> getShopRecords(Long shopId, String period, int offset, String type);
}
