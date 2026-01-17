package com.stillhere.service;

import com.stillhere.domain.entity.CheckInLog;
import com.stillhere.domain.entity.UserStatus;
import com.stillhere.domain.enums.CheckInSource;
import com.stillhere.mapper.CheckInLogMapper;
import com.stillhere.mapper.UserStatusMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/**
 * 打卡核心服务
 * 
 * 负责处理用户打卡逻辑，是"活着么"APP的核心业务逻辑
 * 
 * 【核心流程】
 * 1. 用户点击"续命"按钮 → 调用 checkIn()
 * 2. 检测到手机活动 → 调用 autoCheckInByActivity()
 * 3. 检测到步数超阈值 → 调用 autoCheckInBySteps()
 * 
 * 【事务说明】
 * checkIn 方法使用事务，确保"插入打卡记录"和"更新用户状态"原子执行
 * 任何一个失败都会回滚，保证数据一致性
 * 
 * 【分区优化】
 * 1. check_in_logs 插入时，PostgreSQL 根据 check_in_time 自动路由到对应月份分区
 * 2. user_status 更新时，WHERE 条件包含 user_id（分区键），只更新对应的 Hash 分区
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CheckInService {

    private final CheckInLogMapper checkInLogMapper;
    private final UserStatusMapper userStatusMapper;

    /**
     * 默认倒计时小时数
     * 可在 application.yml 中配置：stillhere.default-countdown-hours
     */
    @Value("${stillhere.default-countdown-hours:24}")
    private int defaultCountdownHours;

    /**
     * 手动打卡
     * 
     * 用户主动点击"续命"按钮时调用
     * 
     * 【事务】
     * 使用事务确保以下操作原子执行：
     * 1. 向 check_in_logs 表插入打卡记录
     * 2. 更新 user_status 表的最后打卡时间和下次截止时间
     * 
     * 【分区剪枝说明】
     * - check_in_logs 插入：根据 checkInTime 自动路由到对应月份分区
     * - user_status 更新：WHERE user_id = ? 确保只更新对应的 Hash 分区
     * 
     * @param userId     用户ID
     * @param deviceInfo 设备信息（JSON格式，可选）
     * @param ipAddress  客户端IP地址（可选）
     * @return 下次打卡截止时间
     */
    @Transactional(rollbackFor = Exception.class)
    public OffsetDateTime checkIn(Long userId, String deviceInfo, String ipAddress) {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime nextDeadline = now.plusHours(defaultCountdownHours);

        log.info("[打卡服务] 用户 {} 开始手动打卡", userId);

        // 1. 插入打卡流水记录
        // 【分区路由】PostgreSQL 根据 checkInTime 自动路由到对应月份分区
        CheckInLog log = new CheckInLog();
        log.setUserId(userId);
        log.setCheckInTime(now);
        log.setSource(CheckInSource.MANUAL);
        log.setDeviceInfo(deviceInfo);
        log.setIpAddress(ipAddress);
        log.setCreatedAt(now);

        int inserted = checkInLogMapper.insertLog(log);
        if (inserted != 1) {
            throw new RuntimeException("插入打卡记录失败");
        }

        // 2. 更新用户状态
        // 【分区剪枝】WHERE user_id = ? 确保只更新对应的 Hash 分区
        int updated = userStatusMapper.updateCheckIn(userId, now, nextDeadline);
        if (updated != 1) {
            // 可能是新用户，需要插入状态记录
            UserStatus status = new UserStatus();
            status.setUserId(userId);
            status.setLastCheckinAt(now);
            status.setNextDeadline(nextDeadline);
            status.setIsAlive(true);
            status.setConsecutiveDays(1);
            status.setTotalCheckins(1L);
            status.setCreatedAt(now);
            status.setUpdatedAt(now);
            userStatusMapper.insert(status);
        }

        CheckInService.log.info("[打卡服务] 用户 {} 手动打卡成功，下次截止时间: {}", userId, nextDeadline);
        return nextDeadline;
    }

    /**
     * 基于手机活动的自动打卡
     * 
     * 当检测到用户使用手机（屏幕解锁、APP使用等）时自动触发
     * 
     * @param userId     用户ID
     * @param deviceInfo 设备信息
     * @return 下次打卡截止时间
     */
    @Transactional(rollbackFor = Exception.class)
    public OffsetDateTime autoCheckInByActivity(Long userId, String deviceInfo) {
        OffsetDateTime now = OffsetDateTime.now();
        OffsetDateTime nextDeadline = now.plusHours(defaultCountdownHours);

        log.info("[打卡服务] 用户 {} 触发活动自动打卡", userId);

        // 插入自动打卡记录
        CheckInLog logRecord = new CheckInLog();
        logRecord.setUserId(userId);
        logRecord.setCheckInTime(now);
        logRecord.setSource(CheckInSource.AUTO_ACTIVITY);
        logRecord.setDeviceInfo(deviceInfo);
        logRecord.setCreatedAt(now);

        checkInLogMapper.insertLog(logRecord);
        userStatusMapper.updateCheckIn(userId, now, nextDeadline);

        log.info("[打卡服务] 用户 {} 活动自动打卡成功", userId);
        return nextDeadline;
    }

    /**
     * 基于步数的自动打卡
     * 
     * 当用户今日步数超过设定阈值时自动触发
     * 阈值默认 100 步，用户可在设置中自定义
     * 
     * @param userId    用户ID
     * @param stepCount 当前步数
     * @param threshold 步数阈值（用户配置）
     * @return 下次打卡截止时间，如果未达阈值返回null
     */
    @Transactional(rollbackFor = Exception.class)
    public OffsetDateTime autoCheckInBySteps(Long userId, int stepCount, int threshold) {
        log.debug("[打卡服务] 用户 {} 上报步数: {}, 阈值: {}", userId, stepCount, threshold);

        // 更新今日步数
        OffsetDateTime now = OffsetDateTime.now();
        userStatusMapper.updateSteps(userId, stepCount, now);

        // 判断是否达到阈值
        if (stepCount < threshold) {
            log.debug("[打卡服务] 用户 {} 步数未达阈值，不触发自动打卡", userId);
            return null;
        }

        log.info("[打卡服务] 用户 {} 步数达到阈值 {}，触发自动打卡", userId, threshold);

        OffsetDateTime nextDeadline = now.plusHours(defaultCountdownHours);

        // 插入步数自动打卡记录
        CheckInLog logRecord = new CheckInLog();
        logRecord.setUserId(userId);
        logRecord.setCheckInTime(now);
        logRecord.setSource(CheckInSource.AUTO_STEPS);
        logRecord.setStepCount(stepCount);
        logRecord.setCreatedAt(now);

        checkInLogMapper.insertLog(logRecord);
        userStatusMapper.updateCheckIn(userId, now, nextDeadline);

        log.info("[打卡服务] 用户 {} 步数自动打卡成功", userId);
        return nextDeadline;
    }

    /**
     * 获取用户当前状态
     * 
     * @param userId 用户ID
     * @return 用户状态，如果不存在返回null
     */
    public UserStatus getUserStatus(Long userId) {
        // 【分区剪枝】selectById 使用 user_id 主键查询，直接定位到对应分区
        return userStatusMapper.selectById(userId);
    }
}
