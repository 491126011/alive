package com.stillhere.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.OffsetDateTime;

/**
 * 用户配置实体类
 */
@Data
@TableName("user_settings")
public class UserSettings {

    @TableId(type = IdType.INPUT)
    private Long userId;

    private Integer countdownHours;

    private Boolean autoCheckinEnabled;

    private Integer stepThreshold;

    private Boolean activityAutoCheckin;

    private Integer reminderBeforeMinutes;

    private Boolean notifyOnAutoCheckin;

    private String timezone;

    @TableField(fill = FieldFill.INSERT)
    private OffsetDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private OffsetDateTime updatedAt;
}
