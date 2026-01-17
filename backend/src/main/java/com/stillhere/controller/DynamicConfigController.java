package com.stillhere.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/config")
public class DynamicConfigController {

    @Value("${stillhere.default-countdown-hours:24}")
    private int defaultCountdownHours;

    @GetMapping
    public ResponseEntity<Map<String, Object>> getAppConfig() {
        Map<String, Object> config = new HashMap<>();

        // --- 核心参数配置 ---
        config.put("defaultCountdownHours", defaultCountdownHours);
        config.put("checkInCoolDownSeconds", 60); // 打卡冷却时间

        // --- UI一文案/主题配置 (实现全动态化) ---
        Map<String, String> uiTexts = new HashMap<>();
        uiTexts.put("appTitle", "Still Here");
        uiTexts.put("mainButtonAlive", "LIVE");
        uiTexts.put("mainButtonDead", "GONE");
        uiTexts.put("statusAlive", "状态正常");
        uiTexts.put("statusDanger", "⚠️ 危险");
        uiTexts.put("statusDead", "💔 已离线");
        uiTexts.put("statsStreak", "连续存活");
        uiTexts.put("statsTotal", "累计续命");
        uiTexts.put("statsSteps", "今日步数");

        config.put("uiTexts", uiTexts);

        // --- 功能开关 ---
        Map<String, Boolean> features = new HashMap<>();
        features.put("enableStepsAutoCheckIn", true);
        features.put("enableActivityCheckIn", false);

        config.put("features", features);

        return ResponseEntity.ok(config);
    }
}
