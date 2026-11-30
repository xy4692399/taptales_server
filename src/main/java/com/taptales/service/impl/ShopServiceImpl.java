package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import java.util.List;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taptales.entity.Shop;
import com.taptales.entity.ShopOwner;
import com.taptales.mapper.ShopMapper;
import com.taptales.service.ShopOwnerService;
import com.taptales.service.ShopService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements ShopService {

    @Autowired
    private ShopOwnerService shopOwnerService;

    @Override
    public Shop getByOwnerId(Long ownerId) {
        // 1. 先查 shop_owner 的 active_shop_id（超级管理员切换商户用）
        ShopOwner owner = shopOwnerService.getById(ownerId);
        if (owner != null && owner.getActiveShopId() != null) {
            Shop active = getById(owner.getActiveShopId());
            if (active != null) return active;
        }
        // 2. 回退：按 owner_id 查第一个关联商户
        List<Shop> shops = list(new LambdaQueryWrapper<Shop>().eq(Shop::getOwnerId, ownerId));
        return shops.isEmpty() ? null : shops.get(0);
    }
}