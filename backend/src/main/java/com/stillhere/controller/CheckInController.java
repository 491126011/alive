package com.stillhere.controller;

import com.stillhere.domain.Result;
import com.stillhere.domain.entity.UserStatus;
import com.stillhere.service.CheckInService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 打卡 API 控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/checkin")
@RequiredArgsConstructor
public class CheckInController {

    private final CheckInService checkInService;

    /**
     * 手动打卡接口
     */
    @PostMapping
    public Result<Map<String, Object>> checkIn(
            @RequestBody(required = false) CheckInRequest body,
            HttpServletRequest request) {

        Long userId = (Long) request.getAttribute("userId");
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        log.info("[打卡API] 收到打卡请求 - 用户: {}", userId);

        String ipAddress = getClientIp(request);
        String deviceInfo = body != null ? body.deviceInfo() : null;

        OffsetDateTime nextDeadline = checkInService.checkIn(userId, deviceInfo, ipAddress);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "打卡成功，续命完成！");
        response.put("nextDeadline", nextDeadline.toString());
        response.put("countdownSeconds",
                java.time.Duration.between(OffsetDateTime.now(), nextDeadline).getSeconds());

        return Result.success(response);
    }

    /**
     * 自动打卡 - 活动检测
     */
    @PostMapping("/auto/activity")
    public Result<Map<String, Object>> autoCheckInByActivity(
            @RequestBody(required = false) CheckInRequest body,
            HttpServletRequest request) {

        Long userId = (Long) request.getAttribute("userId");
        log.info("[打卡API] 收到活动自动打卡请求 - 用户: {}", userId);

        String deviceInfo = body != null ? body.deviceInfo() : null;
        OffsetDateTime nextDeadline = checkInService.autoCheckInByActivity(userId, deviceInfo);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("type", "AUTO_ACTIVITY");
        response.put("nextDeadline", nextDeadline.toString());

        return Result.success(response);
    }

    /**
     * 自动打卡 - 步数检测
     */
    @PostMapping("/auto/steps")
    public Result<Map<String, Object>> autoCheckInBySteps(
            @RequestBody StepCheckInRequest stepRequest,
            HttpServletRequest request) {

        Long userId = (Long) request.getAttribute("userId");
        log.info("[打卡API] 收到步数上报 - 用户: {}, 步数: {}", userId, stepRequest.stepCount());

        int threshold = stepRequest.threshold() != null ? stepRequest.threshold() : 100;
        OffsetDateTime nextDeadline = checkInService.autoCheckInBySteps(
                userId, stepRequest.stepCount(), threshold);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("type", "AUTO_STEPS");
        response.put("stepCount", stepRequest.stepCount());
        response.put("threshold", threshold);

        if (nextDeadline != null) {
            response.put("triggered", true);
            response.put("nextDeadline", nextDeadline.toString());
            response.put("message", "步数达到阈值，自动打卡成功！");
        } else {
            response.put("triggered", false);
            response.put("message", "步数已记录，未达到阈值");
        }

        return Result.success(response);
    }

    /**
     * 获取用户状态
     */
    @GetMapping("/status")
    public Result<Map<String, Object>> getStatus(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        UserStatus status = checkInService.getUserStatus(userId);

        if (status == null) {
            return Result.error(404, "用户状态不存在");
        }

        Map<String, Object> response = new HashMap<>();
        response.put("userId", status.getUserId());
        response.put("isAlive", status.getIsAlive());
        response.put("lastCheckinAt", status.getLastCheckinAt().toString());
        response.put("nextDeadline", status.getNextDeadline().toString());
        response.put("consecutiveDays", status.getConsecutiveDays());
        response.put("totalCheckins", status.getTotalCheckins());
        response.put("todaySteps", status.getTodaySteps());

        if (status.getIsAlive()) {
            long remainingSeconds = java.time.Duration
                    .between(OffsetDateTime.now(), status.getNextDeadline())
                    .getSeconds();
            response.put("countdownSeconds", Math.max(0, remainingSeconds));
        } else {
            response.put("countdownSeconds", 0);
        }

        return Result.success(response);
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    record CheckInRequest(String deviceInfo) {
    }

    record StepCheckInRequest(int stepCount, Integer threshold) {
    }
}
