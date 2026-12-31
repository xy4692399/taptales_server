package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taptales.entity.Drink;
import com.taptales.entity.PromoActivity;
import com.taptales.entity.PromoActivityDrink;
import com.taptales.mapper.DrinkMapper;
import com.taptales.mapper.PromoActivityDrinkMapper;
import com.taptales.mapper.PromoActivityMapper;
import com.taptales.service.PromoActivityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PromoActivityServiceImpl extends ServiceImpl<PromoActivityMapper, PromoActivity> implements PromoActivityService {
    @Autowired
    private PromoActivityDrinkMapper activityDrinkMapper;
    @Autowired
    private DrinkMapper drinkMapper;

    @Override
    public List<PromoActivity> getActiveActivitiesByShopId(Long shopId) {
        return list(new LambdaQueryWrapper<PromoActivity>()
                .eq(PromoActivity::getShopId, shopId)
                .ge(PromoActivity::getEndTime, LocalDateTime.now())
                .orderByDesc(PromoActivity::getCreatedAt));
    }

    @Override
    public List<PromoActivity> getShopPublishedActivities(Long shopId) {
        return list(new LambdaQueryWrapper<PromoActivity>()
                .eq(PromoActivity::getShopId, shopId)
                .eq(PromoActivity::getStatus, 1)
                .orderByDesc(PromoActivity::getCreatedAt));
    }

    @Override
    public List<PromoActivity> getShopAllActivities(Long shopId) {
        return list(new LambdaQueryWrapper<PromoActivity>()
                .eq(PromoActivity::getShopId, shopId)
                .orderByDesc(PromoActivity::getCreatedAt));
    }

    @Override
    public List<PromoActivity> getPublishedActivities() {
        return baseMapper.selectList(new QueryWrapper<PromoActivity>()
                .eq("status", 1)
                .orderByDesc("created_at"));
    }

    @Override
    public Map<String, Object> getActivityWithDrinks(Long activityId) {
        PromoActivity activity = getById(activityId);
        if (activity == null) return null;
        List<PromoActivityDrink> pads = activityDrinkMapper.selectList(
                new LambdaQueryWrapper<PromoActivityDrink>().eq(PromoActivityDrink::getActivityId, activityId));

        // 批量取饮品，避免 N+1；聚合出 drinkName 与 addonType（商户在饮品上指定的加杯规格）
        List<Map<String, Object>> drinkItems = new ArrayList<>();
        if (!pads.isEmpty()) {
            List<Long> drinkIds = pads.stream().map(PromoActivityDrink::getDrinkId).collect(Collectors.toList());
            Map<Long, Drink> drinkMap = drinkMapper.selectBatchIds(drinkIds).stream()
                    .collect(Collectors.toMap(Drink::getId, d -> d, (a, b) -> a));
            for (PromoActivityDrink pad : pads) {
                Map<String, Object> item = new HashMap<>();
                item.put("id", pad.getId());
                item.put("drinkId", pad.getDrinkId());
                item.put("count", pad.getCount());
                Drink d = drinkMap.get(pad.getDrinkId());
                item.put("drinkName", d != null ? d.getName() : "未知饮品");
                item.put("addonType", d != null && d.getAddonType() != null ? d.getAddonType() : 0);
                drinkItems.add(item);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("activity", activity);
        result.put("drinks", drinkItems);
        return result;
    }

    @Override
    public void increaseRemainingTickets(Long activityId, int delta) {
        PromoActivity activity = getById(activityId);
        if (activity != null) {
            activity.setRemainingTickets(Math.max(0, activity.getRemainingTickets() + delta));
            updateById(activity);
        }
    }
}