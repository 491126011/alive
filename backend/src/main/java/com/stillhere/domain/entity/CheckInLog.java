package com.stillhere.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.stillhere.domain.enums.CheckInSource;
import lombok.Data;
import java.time.OffsetDateTime;

/**
 * 打卡流水记录实体类
 * 
 * 对应数据库 check_in_logs 表（按月Range分区）
 * 记录用户每次打卡的详细信息
 * 
 * 【重要】分区说明：
 * 该表按 check_in_time 进行 Range 分区，每月一个分区
 * 所有查询都应该带上 check_in_time 的时间范围条件以触发分区剪枝
 * 
 * 【性能提示】
 * 好的查询：WHERE user_id = ? AND check_in_time >= ? AND check_in_time < ?
 * 差的查询：WHERE user_id = ?（会扫描所有分区）
 */
@Data
@TableName("check_in_logs")
public class CheckInLog {

    /**
     * 记录ID，自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 打卡时间
     * 【重要】这是分区键，查询时必须指定时间范围
     */
    private OffsetDateTime checkInTime;

    /**
     * 打卡来源
     * MANUAL = 手动打卡
     * AUTO_ACTIVITY = 活动自动打卡
     * AUTO_STEPS = 步数自动打卡
     */
    private CheckInSource source;

    /**
     * 设备信息（JSON格式）
     * 包含：设备型号、操作系统版本、APP版本等
     */
    private String deviceInfo;

    /**
     * 打卡时检测到的步数
     * 仅在 source = AUTO_STEPS 时有值
     */
    private Integer stepCount;

    /**
     * 打卡时的IP地址
     */
    private String ipAddress;

    @TableField(fill = FieldFill.INSERT)
    private OffsetDateTime createdAt;
}
