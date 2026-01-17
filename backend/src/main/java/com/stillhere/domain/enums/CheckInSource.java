package com.stillhere.domain.enums;

/**
 * 打卡来源枚举
 * 
 * 用于区分用户是如何完成打卡的：
 * 1. MANUAL - 用户手动点击"续命"按钮
 * 2. AUTO_ACTIVITY - 检测到手机活动（如屏幕解锁、APP使用等）自动打卡
 * 3. AUTO_STEPS - 检测到运动步数超过阈值自动打卡
 */
public enum CheckInSource {
    
    MANUAL("手动打卡"),
    AUTO_ACTIVITY("活动自动打卡"),
    AUTO_STEPS("步数自动打卡");
    
    private final String description;
    
    CheckInSource(String description) {
        this.description = description;
    }
    
    public String getDescription() {
        return description;
    }
}
