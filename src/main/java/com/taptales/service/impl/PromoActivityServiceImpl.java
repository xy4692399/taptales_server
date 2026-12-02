package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taptales.entity.PromoActivity;
import com.taptales.entity.PromoActivityDrink;
import com.taptales.mapper.PromoActivityDrinkMapper;
import com.taptales.mapper.PromoActivityMapper;
import com.taptales.service.PromoActivityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class PromoActivityServiceImpl extends ServiceImpl<PromoActivityMapper, PromoActivity> implements PromoActivityService {
    @Autowired
    private PromoActivityDrinkMapper activityDrinkMapper;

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
        List<PromoActivityDrink> drinks = activityDrinkMapper.selectList(
                new LambdaQueryWrapper<PromoActivityDrink>().eq(PromoActivityDrink::getActivityId, activityId));
        Map<String, Object> result = new HashMap<>();
        result.put("activity", activity);
        result.put("drinks", drinks);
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