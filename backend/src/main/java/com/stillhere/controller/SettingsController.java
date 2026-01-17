package com.stillhere.controller;

import com.stillhere.domain.Result;
import com.stillhere.domain.entity.User;
import com.stillhere.domain.entity.UserSettings;
import com.stillhere.mapper.UserMapper;
import com.stillhere.mapper.UserSettingsMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/settings")
@RequiredArgsConstructor
public class SettingsController {

    private final UserMapper userMapper;
    private final UserSettingsMapper userSettingsMapper;
    private final PasswordEncoder passwordEncoder;
    private final com.stillhere.util.RsaUtil rsaUtil;
    private final com.stillhere.util.EncryptionUtil encryptionUtil;

    @GetMapping("/profile")
    public Result<Map<String, Object>> getProfile(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        User user = userMapper.selectById(userId);
        UserSettings settings = userSettingsMapper.selectById(userId);

        if (settings == null) {
            System.out.println("[Settings] Initializing default settings for user: " + userId);
            settings = new UserSettings();
            settings.setUserId(userId);
            settings.setCountdownHours(24);
            settings.setAutoCheckinEnabled(true);
            settings.setStepThreshold(100);
            settings.setActivityAutoCheckin(true);
            settings.setCreatedAt(OffsetDateTime.now());
            settings.setUpdatedAt(OffsetDateTime.now());
            userSettingsMapper.insert(settings);
        }

        Map<String, Object> data = new HashMap<>();
        data.put("nickname", user.getNickname());

        // 邮箱脱敏: a***b@example.com
        String email = user.getEmail();
        String maskedEmail = email;
        if (email != null && email.contains("@")) {
            String[] parts = email.split("@");
            String name = parts[0];
            if (name.length() > 2) {
                maskedEmail = name.charAt(0) + "***" + name.charAt(name.length() - 1) + "@" + parts[1];
            } else if (name.length() > 0) {
                maskedEmail = name.charAt(0) + "***@" + parts[1];
            }
        }
        data.put("email", email);
        data.put("maskedEmail", maskedEmail);

        // 手机号解密并脱敏: 138****8888
        String rawPhone = encryptionUtil.decrypt(user.getPhone());
        String maskedPhone = rawPhone;
        if (rawPhone != null && rawPhone.length() >= 11) {
            maskedPhone = rawPhone.substring(0, 3) + "****" + rawPhone.substring(rawPhone.length() - 4);
        }
        data.put("phone", rawPhone);
        data.put("maskedPhone", maskedPhone);

        data.put("settings", settings);

        return Result.success(data);
    }

    @PutMapping("/email")
    public Result<Void> updateEmail(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        String email = body.get("email");

        User user = new User();
        user.setId(userId);
        user.setEmail(email);
        user.setUpdatedAt(OffsetDateTime.now());
        userMapper.updateById(user);

        return Result.success("邮箱更新成功", null);
    }

    @PutMapping("/password")
    public Result<Void> updatePassword(@RequestBody Map<String, String> body, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        String oldPassword = rsaUtil.decrypt(body.get("oldPassword"));
        String newPassword = rsaUtil.decrypt(body.get("newPassword"));

        User user = userMapper.selectById(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            return Result.error(400, "旧密码不正确");
        }

        User update = new User();
        update.setId(userId);
        update.setPasswordHash(passwordEncoder.encode(newPassword));
        update.setUpdatedAt(OffsetDateTime.now());
        userMapper.updateById(update);

        return Result.success("密码更新成功", null);
    }

    @PutMapping("/auto-checkin")
    public Result<Void> updateAutoCheckin(@RequestBody UserSettings settings, HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        settings.setUserId(userId);
        settings.setUpdatedAt(OffsetDateTime.now());
        userSettingsMapper.updateById(settings);

        return Result.success("自动打卡设置已更新", null);
    }
}
