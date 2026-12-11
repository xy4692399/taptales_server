package com.taptales.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taptales.entity.User;
import com.taptales.mapper.UserMapper;
import com.taptales.service.UserService;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {
    @Override
    public User getByOpenid(String openid) {
        return getOne(new LambdaQueryWrapper<User>().eq(User::getOpenid, openid));
    }

    @Override
    public User loginOrRegister(String openid, String nickname, String avatarUrl) {
        User user = getByOpenid(openid);
        if (user == null) {
            user = new User();
            user.setOpenid(openid);
            user.setNickname(isBlank(nickname) ? "微信用户" : nickname);
            user.setAvatarUrl(isBlank(avatarUrl) ? null : avatarUrl);
            user.setTotalDrunk(0);
            save(user);
        } else {
            // 登录绝不覆盖用户已完善的资料：昵称/头像的变更必须走 /user/update 接口。
            // 仅当库里该字段为空、且本次传入了有效值时才补填——避免小程序本地缓存被系统
            // 清理（长时间未打开）后，前端传默认值（"微信用户"/空串）把库里已保存的资料冲掉。
            boolean changed = false;
            if (isBlank(user.getNickname()) && !isBlank(nickname)) {
                user.setNickname(nickname);
                changed = true;
            }
            if (isBlank(user.getAvatarUrl()) && !isBlank(avatarUrl)) {
                user.setAvatarUrl(avatarUrl);
                changed = true;
            }
            if (changed) {
                updateById(user);
            }
        }
        return user;
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    @Override
    public User getUserById(Long userId) {
        return getById(userId);
    }
}
