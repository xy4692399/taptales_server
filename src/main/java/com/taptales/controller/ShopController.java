package com.taptales.controller;

import com.taptales.entity.Shop;
import com.taptales.entity.ShopOwner;
import com.taptales.service.ShopOwnerService;
import com.taptales.service.ShopService;
import com.taptales.util.JwtUtil;
import com.taptales.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/shop")
public class ShopController {
    @Autowired
    private ShopService shopService;
    @Autowired
    private ShopOwnerService shopOwnerService;
    @Autowired
    private JwtUtil jwtUtil;
    @PostMapping("/owner/login")
    public Result ownerLogin(@RequestBody Map<String, String> params) {
        String username = params.get("username");
        String password = params.get("password");
        ShopOwner owner = shopOwnerService.login(username, password);
        if (owner == null) return Result.fail(401, "invalid credentials");
        String token = jwtUtil.generateToken(owner.getId(), "shopOwner");
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("ownerId", owner.getId());
        data.put("username", owner.getUsername());
        data.put("realName", owner.getRealName());
        Shop shop = shopService.getByOwnerId(owner.getId());
        data.put("shop", shop);
        return Result.ok(data);
    }

    @GetMapping("/owner/info")
    public Result ownerInfo() {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        ShopOwner owner = shopOwnerService.getById(ownerId);
        if (owner == null) return Result.fail(401, "not logged in");
        Shop shop = shopService.getByOwnerId(ownerId);
        Map<String, Object> data = new HashMap<>();
        data.put("owner", owner);
        data.put("shop", shop);
        return Result.ok(data);
    }

    @GetMapping("/list")
    public Result shopList() {
        List<Shop> shops = shopService.list();
        return Result.ok(shops);
    }

    @PutMapping("/update")
    public Result updateShop(@RequestBody Shop shop) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        Shop existing = shopService.getByOwnerId(ownerId);
        if (existing == null) return Result.fail(401, "shop not found");
        if (shop.getName() != null) existing.setName(shop.getName());
        if (shop.getAddress() != null) existing.setAddress(shop.getAddress());
        if (shop.getPhone() != null) existing.setPhone(shop.getPhone());
        if (shop.getDescription() != null) existing.setDescription(shop.getDescription());
        if (shop.getLogoUrl() != null) existing.setLogoUrl(shop.getLogoUrl());
        shopService.updateById(existing);
        return Result.ok();
    }

    @PutMapping("/status")
    public Result updateShopStatus(@RequestBody Map<String, Integer> params) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        Shop shop = shopService.getByOwnerId(ownerId);
        if (shop == null) return Result.fail(401, "shop not found");
        shop.setStatus(params.get("status"));
        shopService.updateById(shop);
        return Result.ok();
    }

    @PutMapping("/change-password")
    public Result changePassword(@RequestBody Map<String, String> params) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        ShopOwner owner = shopOwnerService.getById(ownerId);
        if (owner == null) return Result.fail(401, "not logged in");
        String oldMd5 = md5(params.get("oldPassword"));
        String newPwd = params.get("newPassword");
        if (!oldMd5.equals(owner.getPassword())) return Result.fail(400, "wrong old password");
        owner.setPassword(md5(newPwd));
        shopOwnerService.updateById(owner);
        return Result.ok();
    }

    @PostMapping("/create-user")
    public Result createUser(@RequestBody Map<String, String> params) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        ShopOwner creator = shopOwnerService.getById(ownerId);
        if (creator == null) return Result.fail(401, "not logged in");
        if (!isSuperAdmin(ownerId)) return Result.fail(403, "仅超级管理员可创建用户");
        String username = params.get("username");
        String password = params.get("password");
        String realName = params.get("realName");
        String phone = params.get("phone");
        String shopName = params.get("shopName");
        if (username == null || username.trim().isEmpty()) return Result.fail("用户名不能为空");
        if (password == null || password.length() < 6) return Result.fail("密码至少6位");
        if (shopOwnerService.getByUsername(username) != null) return Result.fail("用户名已存在");
        ShopOwner newOwner = new ShopOwner();
        newOwner.setUsername(username.trim());
        newOwner.setPassword(md5(password));
        newOwner.setRealName(realName != null ? realName.trim() : "");
        newOwner.setPhone(phone != null ? phone.trim() : "");
        newOwner.setStatus(1);
        shopOwnerService.save(newOwner);
        if (shopName != null && !shopName.trim().isEmpty()) {
            Shop shop = new Shop();
            shop.setName(shopName.trim());
            shop.setAddress(params.get("address") != null ? params.get("address").trim() : "");
            shop.setPhone(params.get("phone") != null ? params.get("phone").trim() : "");
            shop.setDescription(params.get("description") != null ? params.get("description").trim() : "");
            shop.setOwnerId(newOwner.getId());
            shop.setStatus(1);
            shopService.save(shop);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("id", newOwner.getId());
        data.put("username", newOwner.getUsername());
        return Result.ok(data);
    }

    private boolean isSuperAdmin(Long ownerId) {
        ShopOwner owner = shopOwnerService.getById(ownerId);
        return owner != null && "xiaoyi".equals(owner.getUsername());
    }

    @GetMapping("/owner/shop-list")
    public Result ownerShopList() {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        if (!isSuperAdmin(ownerId)) return Result.fail(403, "仅超级管理员可访问");
        List<Shop> shops = shopService.list();
        return Result.ok(shops);
    }

    @PutMapping("/owner/shop")
    public Result ownerUpdateShop(@RequestBody Map<String, String> params) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        if (!isSuperAdmin(ownerId)) return Result.fail(403, "仅超级管理员可操作");
        Long shopId = Long.valueOf(params.get("shopId"));
        Shop shop = shopService.getById(shopId);
        if (shop == null) return Result.fail("商户不存在");
        if (params.get("name") != null) shop.setName(params.get("name"));
        if (params.get("address") != null) shop.setAddress(params.get("address"));
        if (params.get("phone") != null) shop.setPhone(params.get("phone"));
        if (params.get("description") != null) shop.setDescription(params.get("description"));
        shopService.updateById(shop);
        return Result.ok();
    }

    @PostMapping("/owner/create-shop")
    public Result ownerCreateShop(@RequestBody Map<String, String> params) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        if (!isSuperAdmin(ownerId)) return Result.fail(403, "仅超级管理员可操作");
        String name = params.get("name");
        if (name == null || name.trim().isEmpty()) return Result.fail("商户名称不能为空");
        Shop shop = new Shop();
        shop.setName(name.trim());
        shop.setOwnerId(ownerId);
        shop.setAddress(params.get("address") != null ? params.get("address").trim() : "");
        shop.setPhone(params.get("phone") != null ? params.get("phone").trim() : "");
        shop.setDescription(params.get("description") != null ? params.get("description").trim() : "");
        shop.setStatus(1);
        shopService.save(shop);
        return Result.ok(shop.getId());
    }

@PostMapping("/owner/switch-shop")
    public Result switchShop(@RequestBody Map<String, String> params) {
        Long ownerId = com.taptales.util.UserContext.getUserId();
        if (!isSuperAdmin(ownerId)) return Result.fail(403, "仅超级管理员可操作");
        Long shopId = Long.valueOf(params.get("shopId"));
        Shop shop = shopService.getById(shopId);
        if (shop == null) return Result.fail("商户不存在");
        ShopOwner owner = shopOwnerService.getById(ownerId);
        owner.setActiveShopId(shopId);
        shopOwnerService.updateById(owner);
        return Result.ok(shop);
    }

    private String md5(String str) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] bytes = md.digest(str.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return str;
        }
    }
}
