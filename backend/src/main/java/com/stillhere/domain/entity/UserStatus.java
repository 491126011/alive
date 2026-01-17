package com.stillhere.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.OffsetDateTime;

/**
 * 用户实时状态实体类
 * 
 * 对应数据库 user_status 表（8个Hash分区）
 * 这是系统中最高频更新的表，存储用户当前的打卡状态
 * 
 * 【重要】分区说明：
 * 该表按 user_id 进行 Hash 分区，分为 8 个分区
 * 所有查询都应该带上 user_id 条件以触发分区剪枝
 */
@Data
@TableName("user_status")
public class UserStatus {

    /**
     * 用户ID，同时作为主键和分区键
     * 【重要】查询时必须指定此字段
     */
    @TableId(type = IdType.INPUT)
    private Long userId;

    /**
     * 最后打卡时间
     */
    private OffsetDateTime lastCheckinAt;

    /**
     * 下次打卡截止时间
     * 超过此时间未打卡将触发紧急联系人通知
     */
    private OffsetDateTime nextDeadline;

    /**
     * 存活标记
     * TRUE = 正常续命中
     * FALSE = 已超时，需要通知紧急联系人
     */
    private Boolean isAlive;

    /**
     * 连续打卡天数（用于成就系统）
     */
    private Integer consecutiveDays;

    /**
     * 累计打卡次数
     */
    private Long totalCheckins;

    /**
     * 最后检测到的活动时间
     * 用于自动打卡功能
     */
    private OffsetDateTime lastActivityAt;

    /**
     * 今日步数
     * 用于步数自动打卡判断
     */
    private Integer todaySteps;

    @TableField(fill = FieldFill.INSERT)
    private OffsetDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private OffsetDateTime updatedAt;
}
