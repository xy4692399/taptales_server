package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taptales.entity.PromoOrder;
import com.taptales.entity.Redemption;
import com.taptales.entity.Refund;
import com.taptales.entity.User;
import com.taptales.mapper.RedemptionMapper;
import com.taptales.mapper.RefundMapper;
import com.taptales.mapper.UserMapper;
import com.taptales.service.PromoOrderService;
import com.taptales.service.RedemptionService;
import com.taptales.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class RedemptionServiceImpl extends ServiceImpl<RedemptionMapper, Redemption> implements RedemptionService {
    @Autowired
    private PromoOrderService orderService;
    @Autowired
    private UserService userService;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private RefundMapper refundMapper;

    @Override
    @Transactional
    public Redemption redeem(Long orderId, Long userId, Long drinkId, Integer count) {
        PromoOrder order = orderService.getById(orderId);
        if (order == null) throw new RuntimeException("order not found");
        if (order.getStatus() != 1) throw new RuntimeException("order not paid");
        if (!order.getUserId().equals(userId)) throw new RuntimeException("not your order");

        // 存在进行中或已完成的退款申请时禁止核销：避免退款审核通过后、微信回调更新订单状态前的
        // 时间窗口被核销，也兜底回调失败导致订单状态未更新为 2 的情况。
        // refund.status: 0=待审核, 1=已通过(退款中), 3=已退款成功
        Long activeRefundCount = refundMapper.selectCount(
                new LambdaQueryWrapper<Refund>()
                        .eq(Refund::getOrderId, orderId)
                        .in(Refund::getStatus, 0, 1, 3));
        if (activeRefundCount != null && activeRefundCount > 0) {
            throw new RuntimeException("该订单已申请退款或已退款，不可核销");
        }

        List<Redemption> existing = list(new LambdaQueryWrapper<Redemption>()
                .eq(Redemption::getOrderId, orderId));
        int alreadyRedeemed = existing.stream().mapToInt(r -> r.getCount()).sum();
        if (alreadyRedeemed >= order.getTotalCount()) {
            throw new RuntimeException("order fully redeemed");
        }
        int canRedeem = order.getTotalCount() - alreadyRedeemed;
        if (count > canRedeem) {
            throw new RuntimeException("redeem count exceeds remaining");
        }

        Redemption redemption = new Redemption();
        redemption.setOrderId(orderId);
        redemption.setUserId(userId);
        redemption.setShopId(order.getShopId());
        redemption.setDrinkId(drinkId);
        redemption.setCount(count);
        redemption.setRedeemedAt(LocalDateTime.now());
        save(redemption);

        userMapper.increaseDrunkCount(userId, count);
        return redemption;
    }

    @Override
    public List<Redemption> getUserRedemptions(Long userId) {
        return list(new LambdaQueryWrapper<Redemption>()
                .eq(Redemption::getUserId, userId)
                .orderByDesc(Redemption::getRedeemedAt));
    }

    @Override
    public List<Redemption> getShopRedemptions(Long shopId) {
        return list(new LambdaQueryWrapper<Redemption>()
                .eq(Redemption::getShopId, shopId)
                .orderByDesc(Redemption::getRedeemedAt));
    }

    @Override
    public List<Map<String, Object>> getShopRecords(Long shopId, String period, int offset, String type) {
        LocalDateTime[] range = periodRange(period, offset);
        LocalDateTime start = range[0];
        LocalDateTime end = range[1];
        List<Map<String, Object>> result = new ArrayList<>();
        if ("pending".equals(type)) {
            // 未核销：已支付(status=1)且未核销完的订单，按支付时间落在区间内
            List<PromoOrder> orders = orderService.list(new LambdaQueryWrapper<PromoOrder>()
                    .eq(PromoOrder::getShopId, shopId)
                    .eq(PromoOrder::getStatus, 1)
                    .ge(PromoOrder::getPaidAt, start)
                    .lt(PromoOrder::getPaidAt, end)
                    .orderByDesc(PromoOrder::getPaidAt));
            for (PromoOrder o : orders) {
                int redeemed = list(new LambdaQueryWrapper<Redemption>()
                        .eq(Redemption::getOrderId, o.getId()))
                        .stream().mapToInt(Redemption::getCount).sum();
                int remaining = o.getTotalCount() - redeemed;
                if (remaining <= 0) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("orderId", o.getId());
                item.put("orderNo", o.getOrderNo());
                item.put("totalCount", o.getTotalCount());
                item.put("redeemedCount", redeemed);
                item.put("remaining", remaining);
                item.put("time", o.getPaidAt() != null ? o.getPaidAt() : o.getCreatedAt());
                User u = userService.getById(o.getUserId());
                item.put("nickname", u != null ? u.getNickname() : "用户");
                result.add(item);
            }
        } else {
            // 已核销：redemption 记录按核销时间落在区间内
            List<Redemption> list = list(new LambdaQueryWrapper<Redemption>()
                    .eq(Redemption::getShopId, shopId)
                    .ge(Redemption::getRedeemedAt, start)
                    .lt(Redemption::getRedeemedAt, end)
                    .orderByDesc(Redemption::getRedeemedAt));
            for (Redemption r : list) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("id", r.getId());
                item.put("orderId", r.getOrderId());
                item.put("count", r.getCount());
                item.put("time", r.getRedeemedAt());
                if (r.getOrderId() != null) {
                    PromoOrder order = orderService.getById(r.getOrderId());
                    item.put("orderNo", order != null ? order.getOrderNo() : "");
                }
                if (r.getUserId() != null) {
                    User user = userService.getById(r.getUserId());
                    item.put("nickname", user != null ? user.getNickname() : "用户");
                }
                result.add(item);
            }
        }
        return result;
    }

    /**
     * 根据 period（day/month/year）和 offset（0=当前，负数=过去）返回时间范围 [start, end)。
     * 用半开区间避免查历史月/年时把后面周期的数据也带进来；day 不支持翻页（忽略 offset）。
     */
    private LocalDateTime[] periodRange(String period, int offset) {
        LocalDate today = LocalDate.now();
        LocalDate startDate;
        LocalDate endDate; // exclusive
        if ("year".equals(period)) {
            startDate = today.plusYears(offset).withDayOfYear(1);
            endDate = startDate.plusYears(1);
        } else if ("month".equals(period)) {
            YearMonth ym = YearMonth.from(today).plusMonths(offset);
            startDate = ym.atDay(1);
            endDate = ym.plusMonths(1).atDay(1);
        } else { // day
            startDate = today;
            endDate = today.plusDays(1);
        }
        return new LocalDateTime[]{ startDate.atStartOfDay(), endDate.atStartOfDay() };
    }

    @Override
    public List<Map<String, Object>> getLeaderboard(int limit) {
        List<Redemption> all = list();
        Map<Long, Integer> stats = new HashMap<>();
        for (Redemption r : all) {
            stats.merge(r.getUserId(), r.getCount(), Integer::sum);
        }
        List<Map.Entry<Long, Integer>> sorted = stats.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(limit)
                .collect(Collectors.toList());

        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("rank", i + 1);
            entry.put("userId", sorted.get(i).getKey());
            entry.put("count", sorted.get(i).getValue());
            result.add(entry);
        }
        return result;
    }

    @Override
    public Map<String, Object> getUserRedemptionStats(Long userId) {
        List<Redemption> redemptions = list(new LambdaQueryWrapper<Redemption>()
                .eq(Redemption::getUserId, userId));
        int total = redemptions.stream().mapToInt(r -> r.getCount()).sum();
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalCount", total);
        stats.put("redemptionCount", redemptions.size());
        return stats;
    }
}