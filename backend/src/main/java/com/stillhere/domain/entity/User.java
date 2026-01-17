package com.stillhere.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.OffsetDateTime;

/**
 * 用户实体类
 * 
 * 对应数据库 users 表，存储核心账户信息
 */
@Data
@TableName("users")
public class User {

    /**
     * 用户ID，自增主键
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 手机号，主要登录凭证，全局唯一
     */
    private String phone;

    /**
     * 邮箱（可选）
     */
    private String email;

    /**
     * 用户昵称
     */
    private String nickname;

    /**
     * 头像URL
     */
    private String avatarUrl;

    /**
     * 密码哈希（BCrypt加密）
     */
    private String passwordHash;

    /**
     * 账户状态：ACTIVE/INACTIVE/EXPIRED/BANNED
     */
    private String state;

    /**
     * 创建时间
     */
    @TableField(fill = FieldFill.INSERT)
    private OffsetDateTime createdAt;

    /**
     * 更新时间
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private OffsetDateTime updatedAt;
}
