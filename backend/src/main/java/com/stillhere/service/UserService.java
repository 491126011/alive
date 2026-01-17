package com.stillhere.service;

import com.stillhere.domain.entity.User;
import com.stillhere.domain.entity.UserStatus;
import com.stillhere.domain.entity.UserSettings;
import com.stillhere.mapper.UserMapper;
import com.stillhere.mapper.UserStatusMapper;
import com.stillhere.mapper.UserSettingsMapper;
import com.stillhere.util.EncryptionUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final UserStatusMapper userStatusMapper;
    private final UserSettingsMapper userSettingsMapper;
    private final PasswordEncoder passwordEncoder;
    private final EncryptionUtil encryptionUtil;

    @Transactional(rollbackFor = Exception.class)
    public User register(String phone, String password, String email) {
        String encryptedPhone = encryptionUtil.encrypt(phone);

        // 1. 检查手机号是否存在
        if (userMapper.selectCount(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<User>()
                .eq("phone", encryptedPhone)) > 0) {
            throw new RuntimeException("手机号已被注册");
        }

        // 2. 创建用户
        User user = new User();
        user.setPhone(encryptedPhone);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setEmail(email);
        user.setNickname("User" + phone.substring(phone.length() - 4));
        user.setCreatedAt(OffsetDateTime.now());
        user.setUpdatedAt(OffsetDateTime.now());
        userMapper.insert(user);

        // 3. 初始化用户状态
        UserStatus status = new UserStatus();
        if (user.getId() == null) {
            log.error("[用户服务] 插入用户后 ID 仍为空");
            throw new RuntimeException("生成用户ID失败");
        }
        status.setUserId(user.getId());
        status.setIsAlive(true);
        status.setLastCheckinAt(OffsetDateTime.now());
        status.setNextDeadline(OffsetDateTime.now().plusHours(24));
        status.setConsecutiveDays(1);
        status.setTotalCheckins(1L);
        status.setCreatedAt(OffsetDateTime.now());
        status.setUpdatedAt(OffsetDateTime.now());

        log.info("[用户服务] 正在为用户 {} 初始化状态表", user.getId());
        userStatusMapper.insert(status);

        // 4. 初始化用户设置
        UserSettings settings = new UserSettings();
        settings.setUserId(user.getId());
        settings.setCountdownHours(24);
        settings.setAutoCheckinEnabled(true);
        settings.setStepThreshold(100);
        settings.setActivityAutoCheckin(true);
        settings.setReminderBeforeMinutes(60);
        settings.setNotifyOnAutoCheckin(false);
        settings.setTimezone("Asia/Shanghai");
        settings.setCreatedAt(OffsetDateTime.now());
        settings.setUpdatedAt(OffsetDateTime.now());

        log.info("[用户服务] 正在为用户 {} 初始化设置表", user.getId());
        userSettingsMapper.insert(settings);

        return user;
    }
}
