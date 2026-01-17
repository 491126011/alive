package com.stillhere.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stillhere.domain.entity.UserStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.cursor.Cursor;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 用户状态 Mapper
 * 
 * 【重要】分区表查询优化说明
 * user_status 表按 user_id 进行 Hash 分区（8个分区）
 * 所有查询都应带上 user_id 作为条件，以触发分区剪枝
 * 
 * 【性能提示】
 * 好的查询：WHERE user_id = ?
 * 差的查询：不带 user_id 的全表扫描（会扫描所有8个分区）
 */
@Mapper
public interface UserStatusMapper extends BaseMapper<UserStatus> {

    /**
     * 打卡：更新用户状态
     * 原子操作，更新最后打卡时间和下次截止时间
     * 
     * 【分区剪枝】WHERE 条件包含 user_id，只会更新对应分区
     * 
     * @param userId       用户ID（分区键）
     * @param now          当前时间
     * @param nextDeadline 下次截止时间
     * @return 更新的行数
     */
    @Update("""
            UPDATE user_status
            SET last_checkin_at = #{now},
                next_deadline = #{nextDeadline},
                is_alive = TRUE,
                total_checkins = total_checkins + 1,
                updated_at = #{now}
            WHERE user_id = #{userId}
            """)
    int updateCheckIn(@Param("userId") Long userId,
            @Param("now") OffsetDateTime now,
            @Param("nextDeadline") OffsetDateTime nextDeadline);

    /**
     * 更新今日步数（用于自动打卡判断）
     * 
     * @param userId       用户ID
     * @param steps        步数
     * @param activityTime 活动检测时间
     * @return 更新的行数
     */
    @Update("""
            UPDATE user_status
            SET today_steps = #{steps},
                last_activity_at = #{activityTime},
                updated_at = NOW()
            WHERE user_id = #{userId}
            """)
    int updateSteps(@Param("userId") Long userId,
            @Param("steps") Integer steps,
            @Param("activityTime") OffsetDateTime activityTime);

    /**
     * 标记用户为超时状态
     * 
     * @param userId 用户ID
     * @return 更新的行数
     */
    @Update("""
            UPDATE user_status
            SET is_alive = FALSE,
                updated_at = NOW()
            WHERE user_id = #{userId} AND is_alive = TRUE
            """)
    int markAsExpired(@Param("userId") Long userId);

    /**
     * 【核心】游标查询超时用户
     * 
     * 用于 DeadlineJob 定时任务，避免一次性加载百万数据导致 OOM
     * 使用 MyBatis Cursor 实现流式读取
     * 
     * 【分区说明】
     * 虽然这个查询不指定 user_id，但通过 is_alive 和 next_deadline 索引
     * 可以在每个分区上高效执行。PostgreSQL 会并行扫描8个分区
     * 
     * @param deadline 截止时间（查询所有 next_deadline < deadline 的用户）
     * @return 游标迭代器
     */
    @Select("""
            SELECT user_id, last_checkin_at, next_deadline, is_alive,
                   consecutive_days, total_checkins, last_activity_at, today_steps
            FROM user_status
            WHERE is_alive = TRUE AND next_deadline < #{deadline}
            ORDER BY next_deadline
            """)
    Cursor<UserStatus> findExpiredUsersCursor(@Param("deadline") OffsetDateTime deadline);

    /**
     * 分页查询超时用户（备用方案）
     * 
     * 当游标不可用时，使用分页方式批量处理
     * 
     * @param deadline   截止时间
     * @param lastUserId 上一页最后一个用户ID（用于 keyset 分页）
     * @param limit      每页数量
     * @return 超时用户列表
     */
    @Select("""
            SELECT user_id, last_checkin_at, next_deadline, is_alive,
                   consecutive_days, total_checkins, last_activity_at, today_steps
            FROM user_status
            WHERE is_alive = TRUE
              AND next_deadline < #{deadline}
              AND user_id > #{lastUserId}
            ORDER BY user_id
            LIMIT #{limit}
            """)
    List<UserStatus> findExpiredUsersPaginated(@Param("deadline") OffsetDateTime deadline,
            @Param("lastUserId") Long lastUserId,
            @Param("limit") int limit);

    /**
     * 统计超时用户数量
     * 用于监控和报警
     */
    @Select("""
            SELECT COUNT(*)
            FROM user_status
            WHERE is_alive = TRUE AND next_deadline < #{deadline}
            """)
    long countExpiredUsers(@Param("deadline") OffsetDateTime deadline);
}
