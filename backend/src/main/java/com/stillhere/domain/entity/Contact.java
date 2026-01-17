package com.stillhere.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.stillhere.domain.enums.ContactType;
import lombok.Data;
import java.time.OffsetDateTime;

/**
 * 紧急联系人实体类
 * 
 * 对应数据库 contacts 表
 * 存储用户设置的紧急联系人信息，支持多种通知方式
 */
@Data
@TableName(value = "contacts", autoResultMap = true)
public class Contact {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 关联的用户ID
     */
    private Long userId;

    /**
     * 联系人姓名
     */
    private String name;

    /**
     * 与用户的关系（如：父母、配偶、朋友）
     */
    private String relation;

    /**
     * 通知类型
     * EMAIL = 邮件
     * SMS = 短信
     * VOICE_CALL = 语音电话
     * PUSH = APP推送
     */
    @TableField(typeHandler = com.stillhere.config.PostgreSQLEnumTypeHandler.class)
    private ContactType contactType;

    /**
     * 联系方式值
     * 根据 contactType 不同，可能是：
     * - 邮箱地址（EMAIL）
     * - 手机号（SMS/VOICE_CALL）
     * - 推送Token（PUSH）
     */
    private String contactValue;

    /**
     * 是否启用该联系人
     */
    private Boolean isEnabled;

    /**
     * 通知优先级（1最高）
     * 用于控制通知顺序
     */
    private Integer priority;

    /**
     * 上次通知时间
     * 用于限流，避免短时间内重复通知
     */
    private OffsetDateTime lastNotified;

    /**
     * 累计通知次数
     */
    private Integer notifyCount;

    @TableField(fill = FieldFill.INSERT)
    private OffsetDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private OffsetDateTime updatedAt;
}
