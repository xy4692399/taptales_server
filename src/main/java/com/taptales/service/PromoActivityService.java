package com.taptales.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taptales.entity.PromoActivity;

import java.util.List;
import java.util.Map;

public interface PromoActivityService extends IService<PromoActivity> {
    List<PromoActivity> getActiveActivitiesByShopId(Long shopId);
    List<PromoActivity> getShopPublishedActivities(Long shopId);
    List<PromoActivity> getPublishedActivities();
    List<PromoActivity> getShopAllActivities(Long shopId);
    Map<String, Object> getActivityWithDrinks(Long activityId);

    /** Increase (or decrease if delta is negative) the remaining ticket count for an activity. */
    void increaseRemainingTickets(Long activityId, int delta);
}