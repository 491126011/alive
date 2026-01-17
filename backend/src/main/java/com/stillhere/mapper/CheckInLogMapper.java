package com.stillhere.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stillhere.domain.entity.CheckInLog;
import com.stillhere.domain.enums.CheckInSource;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 打卡流水 Mapper
 * 
 * 【重要】分区表查询优化说明
 * check_in_logs 表按 check_in_time 进行 Range 分区（按月）
 * 
 * 【性能关键】所有查询必须带上 check_in_time 的范围条件！
 * 
 * 好的查询（触发分区剪枝，只扫描相关月份分区）：
 * WHERE user_id = 123
 * AND check_in_time >= '2026-01-01'
 * AND check_in_time < '2026-02-01'
 * 
 * 差的查询（扫描所有分区，极其缓慢）：
 * WHERE user_id = 123
 */
@Mapper
public interface CheckInLogMapper extends BaseMapper<CheckInLog> {

        /**
         * 插入打卡记录
         * 
         * 【分区路由】
         * PostgreSQL 会根据 check_in_time 自动将记录插入到对应的月份分区
         * 例如 2026-01-15 的记录会插入 check_in_logs_2026_01 分区
         * 
         * @param log 打卡记录
         * @return 插入的行数
         */
        @Insert("""
                        INSERT INTO check_in_logs (user_id, check_in_time, source, device_info, step_count, ip_address, created_at)
                        VALUES (#{userId}, #{checkInTime}, #{source}::checkin_source,
                               CAST(#{deviceInfo} AS jsonb),
                               #{stepCount},
                               CAST(#{ipAddress} AS inet),
                               #{createdAt})
                        """)
        int insertLog(CheckInLog log);

        /**
         * 查询用户某时间段内的打卡记录
         * 
         * 【分区剪枝】WHERE 条件包含 check_in_time 范围，只扫描相关分区
         * 
         * @param userId    用户ID
         * @param startTime 开始时间（包含）
         * @param endTime   结束时间（不包含）
         * @return 打卡记录列表
         */
        @Select("""
                        SELECT id, user_id, check_in_time, source, device_info, step_count, ip_address, created_at
                        FROM check_in_logs
                        WHERE user_id = #{userId}
                          AND check_in_time >= #{startTime}
                          AND check_in_time < #{endTime}
                        ORDER BY check_in_time DESC
                        """)
        List<CheckInLog> findByUserAndTimeRange(@Param("userId") Long userId,
                        @Param("startTime") OffsetDateTime startTime,
                        @Param("endTime") OffsetDateTime endTime);

        /**
         * 统计用户某时间段内的打卡次数
         * 
         * @param userId    用户ID
         * @param startTime 开始时间
         * @param endTime   结束时间
         * @return 打卡次数
         */
        @Select("""
                        SELECT COUNT(*)
                        FROM check_in_logs
                        WHERE user_id = #{userId}
                          AND check_in_time >= #{startTime}
                          AND check_in_time < #{endTime}
                        """)
        long countByUserAndTimeRange(@Param("userId") Long userId,
                        @Param("startTime") OffsetDateTime startTime,
                        @Param("endTime") OffsetDateTime endTime);

        /**
         * 统计用户某时间段内各来源的打卡次数
         * 用于用户统计页面展示
         */
        @Select("""
                        SELECT source, COUNT(*) as count
                        FROM check_in_logs
                        WHERE user_id = #{userId}
                          AND check_in_time >= #{startTime}
                          AND check_in_time < #{endTime}
                        GROUP BY source
                        """)
        List<CheckInSourceCount> countBySource(@Param("userId") Long userId,
                        @Param("startTime") OffsetDateTime startTime,
                        @Param("endTime") OffsetDateTime endTime);

        /**
         * 打卡来源统计结果
         */
        record CheckInSourceCount(CheckInSource source, Long count) {
        }

        /**
         * 获取用户最近一次打卡记录
         * 
         * 【优化说明】
         * 这个查询只需要最新的一条记录，但因为不知道具体时间
         * 实际实现时建议在应用层传入近期时间范围以触发分区剪枝
         */
        @Select("""
                        SELECT id, user_id, check_in_time, source, device_info, step_count, ip_address, created_at
                        FROM check_in_logs
                        WHERE user_id = #{userId}
                          AND check_in_time >= #{recentStart}
                        ORDER BY check_in_time DESC
                        LIMIT 1
                        """)
        CheckInLog findLatestByUser(@Param("userId") Long userId,
                        @Param("recentStart") OffsetDateTime recentStart);
}
