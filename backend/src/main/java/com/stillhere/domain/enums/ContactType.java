package com.stillhere.domain.enums;

/**
 * 联系人通知类型枚举
 * 
 * 支持四种通知渠道：
 * 1. EMAIL - 邮件通知，适合非紧急情况
 * 2. SMS - 短信通知，快速触达
 * 3. VOICE_CALL - 语音电话，最紧急情况使用
 * 4. PUSH - APP推送，适合已安装APP的联系人
 */
public enum ContactType {
    
    EMAIL("邮件", 3),       // 优先级最低，适合补充通知
    SMS("短信", 2),         // 中等优先级，快速触达
    VOICE_CALL("语音电话", 1), // 最高优先级，紧急呼叫
    PUSH("APP推送", 2);       // 中等优先级，即时通知
    
    private final String description;
    private final int priority; // 优先级：1最高
    
    ContactType(String description, int priority) {
        this.description = description;
        this.priority = priority;
    }
    
    public String getDescription() {
        return description;
    }
    
    public int getPriority() {
        return priority;
    }
}
