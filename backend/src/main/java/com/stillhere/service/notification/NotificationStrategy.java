package com.stillhere.service.notification;

import com.stillhere.domain.enums.ContactType;

/**
 * 通知策略接口
 * 
 * 【设计模式】策略模式 (Strategy Pattern)
 * 
 * 定义统一的通知发送接口，不同的通知渠道有不同的实现：
 * - EmailStrategy: 邮件通知
 * - SmsStrategy: 短信通知
 * - VoiceCallStrategy: 语音电话通知
 * - PushStrategy: APP推送通知
 * 
 * 这种设计的优势：
 * 1. 开闭原则：新增通知渠道只需新增策略类，无需修改现有代码
 * 2. 单一职责：每个策略类只负责一种通知方式
 * 3. 可测试性：每个策略可独立单元测试
 * 4. 运行时切换：可以根据联系人配置动态选择策略
 */
public interface NotificationStrategy {

    /**
     * 发送通知
     * 
     * @param target  目标地址（邮箱/手机号/推送Token）
     * @param message 通知内容
     * @return 是否发送成功
     */
    boolean send(String target, String message);

    /**
     * 获取该策略对应的联系人类型
     * 用于 NotificationFactory 自动注册策略
     * 
     * @return 联系人类型枚举
     */
    ContactType getType();

    /**
     * 获取策略名称（用于日志记录）
     */
    default String getName() {
        return getType().getDescription();
    }
}
