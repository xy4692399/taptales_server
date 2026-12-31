package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taptales.entity.Drink;
import com.taptales.entity.PromoOrder;
import com.taptales.entity.PromoActivity;
import com.taptales.entity.PromoActivityDrink;
import com.taptales.entity.User;
import com.taptales.mapper.DrinkMapper;
import com.taptales.mapper.PromoActivityDrinkMapper;
import com.taptales.mapper.PromoOrderMapper;
import com.taptales.service.PromoActivityService;
import com.taptales.service.PromoOrderService;
import com.taptales.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class PromoOrderServiceImpl extends ServiceImpl<PromoOrderMapper, PromoOrder> implements PromoOrderService {
    private static final AtomicLong seq = new AtomicLong(0);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Autowired
    private PromoActivityService activityService;
    @Autowired
    private UserService userService;
    @Autowired
    private PromoActivityDrinkMapper activityDrinkMapper;
    @Autowired
    private DrinkMapper drinkMapper;

    /** 普通款加杯加价 */
    private static final java.math.BigDecimal ADDON_NORMAL_PRICE = new java.math.BigDecimal("10");
    /** 尊贵款加杯加价 */
    private static final java.math.BigDecimal ADDON_PREMIUM_PRICE = new java.math.BigDecimal("15");

    @Override
    @Transactional
    public PromoOrder createOrder(Long userId, Long activityId, Integer addonType) {
        PromoActivity activity = activityService.getById(activityId);
        if (activity == null || activity.getStatus() != 1) {
            throw new RuntimeException("活动不存在或已下架");
        }
        long paidCount = count(new LambdaQueryWrapper<PromoOrder>()
                .eq(PromoOrder::getActivityId, activityId)
                .eq(PromoOrder::getStatus, 1));
        if (paidCount >= activity.getTotalTickets()) {
            throw new RuntimeException("活动已售罄");
        }
        if (activity.getEndTime().isBefore(LocalDateTime.now())) {
            throw new RuntimeException("活动已结束");
        }

        // 加杯选项由商户在饮品上指定：查询活动包含饮品的 addonType 集合，
        // 仅允许用户选择该活动实际提供的加杯规格，防止篡改请求多付/少付。
        Set<Integer> offered = getOfferedAddonTypes(activityId);

        int type = (addonType == null) ? 0 : addonType;
        if (type != 0 && !offered.contains(type)) {
            // 用户请求了一个该活动不提供的加杯规格，视为不加杯（而非报错），保证下单不被打断
            type = 0;
        }
        java.math.BigDecimal addonPrice = java.math.BigDecimal.ZERO;
        if (type == 1) {
            addonPrice = ADDON_NORMAL_PRICE;
        } else if (type == 2) {
            addonPrice = ADDON_PREMIUM_PRICE;
        } else {
            type = 0;
        }

        String orderNo = "TT" + LocalDateTime.now().format(FMT) + String.format("%06d", seq.incrementAndGet());
        PromoOrder order = new PromoOrder();
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setActivityId(activityId);
        order.setShopId(activity.getShopId());
        order.setTotalPrice(activity.getPrice().add(addonPrice));
        order.setTotalCount(1);
        order.setAddonType(type);
        order.setStatus(0);
        save(order);
        return order;
    }

    /** 查询活动包含饮品的 addonType 集合（可能包含 0/1/2 的任意组合） */
    private Set<Integer> getOfferedAddonTypes(Long activityId) {
        List<PromoActivityDrink> pads = activityDrinkMapper.selectList(
                new LambdaQueryWrapper<PromoActivityDrink>().eq(PromoActivityDrink::getActivityId, activityId));
        if (pads.isEmpty()) return new HashSet<>();
        List<Long> drinkIds = pads.stream().map(PromoActivityDrink::getDrinkId).collect(Collectors.toList());
        return drinkMapper.selectBatchIds(drinkIds).stream()
                .map(Drink::getAddonType)
                .filter(t -> t != null)
                .collect(Collectors.toSet());
    }

    @Override
    public PromoOrder getOrderByNo(String orderNo) {
        return getOne(new LambdaQueryWrapper<PromoOrder>().eq(PromoOrder::getOrderNo, orderNo));
    }

    @Override
    public List<PromoOrder> getUserOrders(Long userId) {
        // Only show PAID orders to the user
        return list(new LambdaQueryWrapper<PromoOrder>()
                .eq(PromoOrder::getUserId, userId)
                .eq(PromoOrder::getStatus, 1)
                .orderByDesc(PromoOrder::getCreatedAt));
    }

    @Override
    public List<PromoOrder> getUserOrdersAll(Long userId) {
        // Return ALL orders regardless of status so users can see pending ones
        // and manually sync them after payment
        return list(new LambdaQueryWrapper<PromoOrder>()
                .eq(PromoOrder::getUserId, userId)
                .orderByDesc(PromoOrder::getCreatedAt));
    }

    @Override
    public List<PromoOrder> getShopOrders(Long shopId) {
        return list(new LambdaQueryWrapper<PromoOrder>()
                .eq(PromoOrder::getShopId, shopId)
                .eq(PromoOrder::getStatus, 1)
                .orderByDesc(PromoOrder::getCreatedAt));
    }

    @Override
    @Transactional
    public boolean payOrder(Long orderId) {
        PromoOrder order = getById(orderId);
        if (order == null || order.getStatus() != 0) return false;

        PromoActivity activity = activityService.getById(order.getActivityId());
        if (activity == null || activity.getRemainingTickets() <= 0) {
            throw new RuntimeException("库存不足");
        }
        activity.setRemainingTickets(activity.getRemainingTickets() - 1);
        activityService.updateById(activity);

        order.setStatus(1);
        order.setPaidAt(LocalDateTime.now());
        updateById(order);
        return true;
    }

    @Override
    public Map<String, Object> getOrderWithDetails(Long orderId) {
        PromoOrder order = getById(orderId);
        if (order == null) return null;
        PromoActivity activity = activityService.getById(order.getActivityId());
        User user = userService.getById(order.getUserId());
        Map<String, Object> result = new HashMap<>();
        result.put("order", order);
        result.put("activity", activity);
        result.put("user", user);
        return result;
    }
}