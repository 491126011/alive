package com.stillhere.job;

import com.stillhere.domain.entity.Contact;
import com.stillhere.domain.entity.UserStatus;
import com.stillhere.mapper.ContactMapper;
import com.stillhere.mapper.UserStatusMapper;
import com.stillhere.service.notification.NotificationFactory;
import com.stillhere.service.notification.NotificationStrategy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.cursor.Cursor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 超时监控定时任务
 * 
 * 【核心职责】
 * 定期检查所有用户的打卡状态，对超时未打卡的用户：
 * 1. 标记为"已过期"状态
 * 2. 向其紧急联系人发送通知
 * 
 * 【关键技术难点：避免 OOM】
 * 面对 1000万+ 用户，不能一次性加载所有超时用户到内存
 * 
 * 解决方案：使用 MyBatis Cursor（游标）流式读取
 * - Cursor 背后使用数据库游标，一次只加载少量数据
 * - 处理完一批再加载下一批，内存占用恒定
 * - 需要在事务内执行（@Transactional）
 * 
 * 备用方案：Keyset 分页
 * - 如果游标不可用，使用基于主键的分页
 * - 每次查询 WHERE user_id > lastId LIMIT 500
 * - 分页效率高于传统 OFFSET 分页
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeadlineJob {

    private final UserStatusMapper userStatusMapper;
    private final ContactMapper contactMapper;
    private final NotificationFactory notificationFactory;

    /**
     * 每批处理的用户数量
     * 控制单次数据库操作的数据量，避免长事务
     */
    @Value("${stillhere.job.batch-size:500}")
    private int batchSize;

    /**
     * 最大重试次数
     */
    @Value("${stillhere.job.max-retries:3}")
    private int maxRetries;

    /**
     * 定时任务：每分钟执行一次
     * 
     * 使用 cron 表达式确保精确控制：
     * - 每分钟的第0秒执行
     * - 避免任务重叠执行
     * 
     * 【执行流程】
     * 1. 统计当前超时用户数量（用于监控）
     * 2. 使用游标流式读取超时用户
     * 3. 逐个处理：标记过期 + 发送通知
     * 4. 记录处理结果日志
     */
    @Scheduled(cron = "0 * * * * ?") // 每分钟执行
    public void checkDeadlines() {
        OffsetDateTime now = OffsetDateTime.now();
        log.info("[超时监控] 开始执行，当前时间: {}", now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));

        try {
            // 1. 统计超时用户数量（用于监控报警）
            long expiredCount = userStatusMapper.countExpiredUsers(now);
            if (expiredCount == 0) {
                log.info("[超时监控] 无超时用户，任务结束");
                return;
            }
            log.warn("[超时监控] 发现 {} 个超时用户，开始处理", expiredCount);

            // 2. 处理超时用户
            // 优先使用游标方式，如果失败则使用分页方式
            int processed = processWithCursor(now);
            if (processed == 0) {
                log.info("[超时监控] 游标处理失败，切换到分页处理");
                processed = processWithPagination(now);
            }

            log.info("[超时监控] 处理完成，共处理 {} 个用户", processed);

        } catch (Exception e) {
            log.error("[超时监控] 任务执行异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 使用游标流式处理超时用户
     * 
     * 【游标原理】
     * MyBatis Cursor 底层使用 JDBC ResultSet 的 FORWARD_ONLY 模式
     * 数据库只发送当前需要的数据行，内存占用极低
     * 
     * 【必须在事务内执行】
     * 游标需要保持数据库连接和结果集，事务结束后游标才会关闭
     * 
     * @param deadline 截止时间
     * @return 处理的用户数量
     */
    @Transactional(readOnly = true)
    public int processWithCursor(OffsetDateTime deadline) {
        AtomicInteger processedCount = new AtomicInteger(0);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        try (Cursor<UserStatus> cursor = userStatusMapper.findExpiredUsersCursor(deadline)) {
            // 流式遍历，每次只从数据库获取少量数据
            cursor.forEach(userStatus -> {
                try {
                    processExpiredUser(userStatus);
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    log.error("[超时监控] 处理用户 {} 失败: {}",
                            userStatus.getUserId(), e.getMessage());
                    failCount.incrementAndGet();
                }
                processedCount.incrementAndGet();

                // 每处理 100 个用户输出一次进度
                if (processedCount.get() % 100 == 0) {
                    log.info("[超时监控] 已处理 {} 个用户", processedCount.get());
                }
            });

        } catch (Exception e) {
            log.error("[超时监控] 游标处理异常: {}", e.getMessage(), e);
            return 0; // 返回0表示游标方式失败
        }

        log.info("[超时监控] 游标处理完成 - 总数: {}, 成功: {}, 失败: {}",
                processedCount.get(), successCount.get(), failCount.get());
        return processedCount.get();
    }

    /**
     * 使用分页处理超时用户（备用方案）
     * 
     * 【Keyset 分页】
     * 使用 WHERE user_id > lastUserId 替代传统的 OFFSET 分页
     * 
     * 优势：
     * - 性能稳定：不会因为 OFFSET 增大而变慢
     * - 避免重复：不会因为数据变化导致重复处理或遗漏
     * 
     * @param deadline 截止时间
     * @return 处理的用户数量
     */
    public int processWithPagination(OffsetDateTime deadline) {
        int totalProcessed = 0;
        Long lastUserId = 0L; // 上一页最后一个用户 ID

        while (true) {
            // 分页查询，每次取 batchSize 条
            List<UserStatus> batch = userStatusMapper.findExpiredUsersPaginated(
                    deadline, lastUserId, batchSize);

            if (batch.isEmpty()) {
                break; // 没有更多数据，退出循环
            }

            log.debug("[超时监控] 分页处理 - 获取 {} 个用户, lastUserId: {}",
                    batch.size(), lastUserId);

            for (UserStatus userStatus : batch) {
                try {
                    processExpiredUser(userStatus);
                    totalProcessed++;
                } catch (Exception e) {
                    log.error("[超时监控] 处理用户 {} 失败: {}",
                            userStatus.getUserId(), e.getMessage());
                }
            }

            // 更新 lastUserId 用于下一页
            lastUserId = batch.get(batch.size() - 1).getUserId();

            // 如果获取的数据少于 batchSize，说明已经是最后一页
            if (batch.size() < batchSize) {
                break;
            }
        }

        log.info("[超时监控] 分页处理完成，共处理 {} 个用户", totalProcessed);
        return totalProcessed;
    }

    /**
     * 处理单个超时用户
     * 
     * 1. 将用户状态标记为"已过期"
     * 2. 查询用户的所有启用的紧急联系人
     * 3. 向每个联系人发送通知
     * 
     * @param userStatus 用户状态
     */
    private void processExpiredUser(UserStatus userStatus) {
        Long userId = userStatus.getUserId();
        log.info("[超时监控] 开始处理超时用户: {}, 截止时间: {}",
                userId, userStatus.getNextDeadline());

        // 1. 标记用户为已过期
        int updated = userStatusMapper.markAsExpired(userId);
        if (updated == 0) {
            // 可能已被其他实例处理，或用户已打卡
            log.debug("[超时监控] 用户 {} 状态已变更，跳过处理", userId);
            return;
        }

        // 2. 查询紧急联系人
        List<Contact> contacts = contactMapper.findEnabledByUser(userId);
        if (contacts.isEmpty()) {
            log.warn("[超时监控] 用户 {} 没有设置紧急联系人", userId);
            return;
        }

        // 3. 构建通知消息
        String message = buildNotificationMessage(userStatus);

        // 4. 向每个联系人发送通知
        for (Contact contact : contacts) {
            sendNotification(contact, message);
        }

        log.info("[超时监控] 用户 {} 处理完成，已通知 {} 个联系人", userId, contacts.size());
    }

    /**
     * 构建通知消息内容
     */
    private String buildNotificationMessage(UserStatus userStatus) {
        OffsetDateTime lastCheckin = userStatus.getLastCheckinAt();
        String lastCheckinStr = lastCheckin != null
                ? lastCheckin.format(DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm"))
                : "未知";

        return String.format(
                "您关注的用户已超过设定时间未打卡。最后打卡时间：%s。请尽快联系确认其安全状况。",
                lastCheckinStr);
    }

    /**
     * 发送通知给联系人
     * 
     * 使用 NotificationFactory 获取对应的通知策略
     * 支持重试机制
     */
    private void sendNotification(Contact contact, String message) {
        NotificationStrategy strategy = notificationFactory.getStrategy(contact.getContactType());
        if (strategy == null) {
            log.error("[超时监控] 未找到联系人类型 {} 的通知策略", contact.getContactType());
            return;
        }

        log.info("[超时监控] 发送通知 -> 类型: {}, 联系人: {}",
                contact.getContactType(), contact.getName());

        boolean success = notificationFactory.sendWithRetry(
                contact.getContactType(),
                contact.getContactValue(),
                message,
                maxRetries);

        if (success) {
            // 更新联系人的通知记录
            contactMapper.updateNotified(contact.getId(), OffsetDateTime.now());
        } else {
            log.error("[超时监控] 通知发送失败 -> 联系人: {}, 类型: {}",
                    contact.getName(), contact.getContactType());
        }
    }
}
