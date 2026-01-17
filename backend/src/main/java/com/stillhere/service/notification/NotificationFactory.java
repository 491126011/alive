package com.stillhere.service.notification;

import com.stillhere.domain.enums.ContactType;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 通知策略工厂
 * 
 * 【设计模式】工厂模式 + 策略模式
 * 
 * 负责管理和分发所有通知策略：
 * 1. 自动注册所有实现了 NotificationStrategy 接口的策略
 * 2. 根据联系人类型返回对应的策略实例
 * 3. 提供批量发送和重试机制
 * 
 * 【使用方式】
 * 
 * @Autowired
 *            private NotificationFactory notificationFactory;
 * 
 *            // 单个发送
 *            notificationFactory.getStrategy(ContactType.SMS).send(phone,
 *            message);
 * 
 *            // 批量发送给用户的所有联系人
 *            notificationFactory.notifyAll(contacts, message);
 */
@Slf4j
@Component
public class NotificationFactory {

    /**
     * 策略映射表
     * Key: 联系人类型
     * Value: 对应的通知策略
     */
    private final Map<ContactType, NotificationStrategy> strategyMap = new EnumMap<>(ContactType.class);

    /**
     * 所有可用的通知策略（由Spring自动注入）
     */
    private final List<NotificationStrategy> strategies;

    public NotificationFactory(List<NotificationStrategy> strategies) {
        this.strategies = strategies;
    }

    /**
     * 初始化：自动注册所有策略
     * 
     * 利用 Spring 的依赖注入，自动收集所有实现了 NotificationStrategy 接口的 Bean
     * 然后按照各策略声明的 getType() 进行映射
     */
    @PostConstruct
    public void init() {
        for (NotificationStrategy strategy : strategies) {
            ContactType type = strategy.getType();
            strategyMap.put(type, strategy);
            log.info("[通知工厂] 注册策略: {} -> {}", type, strategy.getClass().getSimpleName());
        }
        log.info("[通知工厂] 初始化完成，共注册 {} 个策略", strategyMap.size());
    }

    /**
     * 根据联系人类型获取对应的通知策略
     * 
     * @param type 联系人类型
     * @return 对应的通知策略，如果不存在则返回null
     */
    public NotificationStrategy getStrategy(ContactType type) {
        NotificationStrategy strategy = strategyMap.get(type);
        if (strategy == null) {
            log.warn("[通知工厂] 未找到类型 {} 对应的策略", type);
        }
        return strategy;
    }

    /**
     * 发送通知（带重试机制）
     * 
     * @param type       联系人类型
     * @param target     目标地址
     * @param message    消息内容
     * @param maxRetries 最大重试次数
     * @return 是否发送成功
     */
    public boolean sendWithRetry(ContactType type, String target, String message, int maxRetries) {
        NotificationStrategy strategy = getStrategy(type);
        if (strategy == null) {
            return false;
        }

        for (int attempt = 1; attempt <= maxRetries; attempt++) {
            try {
                if (strategy.send(target, message)) {
                    return true;
                }
                log.warn("[通知工厂] 发送失败，尝试重试 {}/{}", attempt, maxRetries);
            } catch (Exception e) {
                log.error("[通知工厂] 发送异常，尝试重试 {}/{}: {}", attempt, maxRetries, e.getMessage());
            }

            // 指数退避等待
            if (attempt < maxRetries) {
                try {
                    Thread.sleep((long) Math.pow(2, attempt) * 100);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        return false;
    }

    /**
     * 检查指定类型的策略是否可用
     */
    public boolean isStrategyAvailable(ContactType type) {
        return strategyMap.containsKey(type);
    }

    /**
     * 获取所有已注册的联系人类型
     */
    public List<ContactType> getAvailableTypes() {
        return List.copyOf(strategyMap.keySet());
    }
}
