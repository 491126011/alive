-- ============================================================================
-- "活着么" (Still Here) - PostgreSQL 数据库初始化脚本
-- 版本: MVP 1.0
-- 目标: 支撑 1000万+ 用户的高并发打卡系统
-- ============================================================================

-- ============================================================================
-- 1. 创建枚举类型
-- ============================================================================

-- 联系人通知方式枚举
-- 支持四种通知渠道：邮件、短信、语音电话、APP推送
CREATE TYPE contact_type AS ENUM ('EMAIL', 'SMS', 'VOICE_CALL', 'PUSH');

-- 用户状态枚举
CREATE TYPE user_state AS ENUM ('ACTIVE', 'INACTIVE', 'EXPIRED', 'BANNED');

-- 打卡来源枚举
-- 用于区分手动打卡和自动打卡（基于活动检测）
CREATE TYPE checkin_source AS ENUM ('MANUAL', 'AUTO_ACTIVITY', 'AUTO_STEPS');

-- ============================================================================
-- 2. 用户主表 (users)
-- 核心用户信息表，存储基本账户数据
-- ============================================================================

CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    phone           VARCHAR(100) NOT NULL UNIQUE,           -- 手机号，主要登录凭证
    email           VARCHAR(100),                          -- 邮箱（可选）
    nickname        VARCHAR(50) NOT NULL DEFAULT '用户',   -- 昵称
    avatar_url      VARCHAR(500),                          -- 头像URL
    password_hash   VARCHAR(255) NOT NULL,                 -- 密码哈希（BCrypt）
    state           user_state NOT NULL DEFAULT 'ACTIVE',  -- 账户状态
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 索引：按手机号快速查找
CREATE INDEX idx_users_phone ON users(phone);
-- 索引：按邮箱查找
CREATE INDEX idx_users_email ON users(email) WHERE email IS NOT NULL;

COMMENT ON TABLE users IS '用户主表 - 存储核心账户信息';
COMMENT ON COLUMN users.phone IS '手机号，主要登录凭证，全局唯一';
COMMENT ON COLUMN users.state IS '账户状态：ACTIVE激活/INACTIVE休眠/EXPIRED已失效/BANNED已封禁';

-- ============================================================================
-- 3. 用户配置表 (user_settings)
-- 存储用户个性化配置，包括自动打卡阈值
-- ============================================================================

CREATE TABLE user_settings (
    user_id                 BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    
    -- 倒计时设置
    countdown_hours         INTEGER NOT NULL DEFAULT 24,           -- 打卡倒计时（小时），默认24小时
    
    -- 自动打卡配置
    auto_checkin_enabled    BOOLEAN NOT NULL DEFAULT TRUE,         -- 是否启用自动打卡
    step_threshold          INTEGER NOT NULL DEFAULT 100,          -- 自动打卡步数阈值（用户可配置）
    activity_auto_checkin   BOOLEAN NOT NULL DEFAULT TRUE,         -- 检测到手机活动时自动打卡
    
    -- 通知设置
    reminder_before_minutes INTEGER NOT NULL DEFAULT 60,           -- 到期前多少分钟提醒用户
    notify_on_auto_checkin  BOOLEAN NOT NULL DEFAULT FALSE,        -- 自动打卡时是否通知用户
    
    -- 时区设置（用于正确计算倒计时）
    timezone                VARCHAR(50) NOT NULL DEFAULT 'Asia/Shanghai',
    
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE user_settings IS '用户配置表 - 个性化设置包括自动打卡阈值';
COMMENT ON COLUMN user_settings.step_threshold IS '自动打卡步数阈值，默认100步，用户可自定义调整';
COMMENT ON COLUMN user_settings.countdown_hours IS '用户设定的打卡倒计时小时数，必须在此时间内打卡续命';

-- ============================================================================
-- 4. 用户实时状态表 (user_status) - Hash 分区
-- 【核心高频表】存储用户当前打卡状态
-- 
-- ** 痛点分析 **
-- 1000万用户频繁更新打卡时间，造成严重的 Update 热点
-- 
-- ** 分区策略 **
-- 使用 Hash Partitioning 按 user_id 分为 8 个分区
-- 将写入压力均匀分散到 8 个物理分区，有效降低锁竞争和I/O瓶颈
-- ============================================================================

CREATE TABLE user_status (
    user_id             BIGINT NOT NULL,                           -- 关联用户ID
    last_checkin_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),        -- 最后打卡时间
    next_deadline       TIMESTAMPTZ NOT NULL,                      -- 下次打卡截止时间
    is_alive            BOOLEAN NOT NULL DEFAULT TRUE,             -- 当前是否存活（未超时）
    consecutive_days    INTEGER NOT NULL DEFAULT 0,                -- 连续打卡天数
    total_checkins      BIGINT NOT NULL DEFAULT 0,                 -- 累计打卡次数
    last_activity_at    TIMESTAMPTZ,                               -- 最后检测到的活动时间
    today_steps         INTEGER NOT NULL DEFAULT 0,                -- 今日步数
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    PRIMARY KEY (user_id)  -- 分区键必须是主键的一部分
) PARTITION BY HASH (user_id);

-- 创建 8 个 Hash 分区，均匀分散 I/O 压力
-- 分区数量选择 8 是考虑到：
-- 1. 通常服务器有 4-8 核 CPU，8分区可以充分利用并行能力
-- 2. 8 是 2 的幂次，哈希分布更均匀
-- 3. 后续扩展可以考虑 16 或 32 分区

CREATE TABLE user_status_p0 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 0);
CREATE TABLE user_status_p1 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 1);
CREATE TABLE user_status_p2 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 2);
CREATE TABLE user_status_p3 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 3);
CREATE TABLE user_status_p4 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 4);
CREATE TABLE user_status_p5 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 5);
CREATE TABLE user_status_p6 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 6);
CREATE TABLE user_status_p7 PARTITION OF user_status FOR VALUES WITH (MODULUS 8, REMAINDER 7);

-- 索引：查询超时用户（DeadlineJob 定时任务使用）
-- 注意：分区表的索引会自动在每个分区上创建
CREATE INDEX idx_user_status_deadline ON user_status(next_deadline) WHERE is_alive = TRUE;

-- 索引：按最后打卡时间排序（用于统计和展示）
CREATE INDEX idx_user_status_last_checkin ON user_status(last_checkin_at DESC);

COMMENT ON TABLE user_status IS '用户实时状态表 - 8个Hash分区分散高并发Update压力';
COMMENT ON COLUMN user_status.next_deadline IS '下次打卡截止时间，超过此时间未打卡将触发紧急联系人通知';
COMMENT ON COLUMN user_status.is_alive IS '存活标记：TRUE=正常续命中，FALSE=已超时需要通知';

-- ============================================================================
-- 5. 打卡流水表 (check_in_logs) - Range 分区
-- 【核心高写入表】记录每次打卡的详细日志
-- 
-- ** 痛点分析 **
-- 随着时间推移，打卡记录会无限膨胀，单表可能达到数十亿行
-- 查询历史数据时全表扫描极其缓慢
-- 
-- ** 分区策略 **
-- 使用 Range Partitioning 按月分区 (按 check_in_time 字段)
-- 优势：
-- 1. 查询自动触发分区剪枝，只扫描相关月份
-- 2. 归档历史数据只需 DETACH/DROP 对应分区，秒级完成
-- 3. 每个分区独立维护，VACUUM 效率高
-- ============================================================================

CREATE TABLE check_in_logs (
    id              BIGSERIAL,
    user_id         BIGINT NOT NULL,                               -- 关联用户ID
    check_in_time   TIMESTAMPTZ NOT NULL DEFAULT NOW(),            -- 打卡时间（分区键）
    source          checkin_source NOT NULL DEFAULT 'MANUAL',      -- 打卡来源
    device_info     JSONB,                                         -- 设备信息（可选）
    location        POINT,                                         -- 打卡位置（可选，用于轨迹功能扩展）
    step_count      INTEGER,                                       -- 当次检测到的步数（自动打卡时记录）
    ip_address      INET,                                          -- 打卡IP地址
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    -- 分区表主键必须包含分区键
    PRIMARY KEY (id, check_in_time)
) PARTITION BY RANGE (check_in_time);

-- 预创建未来 3 个月的分区 (2026年1月-3月)
-- 生产环境建议使用 pg_partman 扩展自动管理分区创建和归档

-- 2026年1月分区
CREATE TABLE check_in_logs_2026_01 PARTITION OF check_in_logs
    FOR VALUES FROM ('2026-01-01 00:00:00+08') TO ('2026-02-01 00:00:00+08');

-- 2026年2月分区
CREATE TABLE check_in_logs_2026_02 PARTITION OF check_in_logs
    FOR VALUES FROM ('2026-02-01 00:00:00+08') TO ('2026-03-01 00:00:00+08');

-- 2026年3月分区
CREATE TABLE check_in_logs_2026_03 PARTITION OF check_in_logs
    FOR VALUES FROM ('2026-03-01 00:00:00+08') TO ('2026-04-01 00:00:00+08');

-- 2026年4月分区（预留）
CREATE TABLE check_in_logs_2026_04 PARTITION OF check_in_logs
    FOR VALUES FROM ('2026-04-01 00:00:00+08') TO ('2026-05-01 00:00:00+08');

-- 索引：按用户ID和时间查询打卡历史
-- 【重要】查询时必须携带 check_in_time 范围条件以触发分区剪枝
CREATE INDEX idx_check_in_logs_user_time ON check_in_logs(user_id, check_in_time DESC);

-- 索引：按来源统计
CREATE INDEX idx_check_in_logs_source ON check_in_logs(source, check_in_time);

COMMENT ON TABLE check_in_logs IS '打卡流水表 - 按月Range分区，便于归档和高效查询';
COMMENT ON COLUMN check_in_logs.check_in_time IS '打卡时间，同时作为分区键，查询时必须带上时间范围';
COMMENT ON COLUMN check_in_logs.source IS '打卡来源：MANUAL手动/AUTO_ACTIVITY活动检测/AUTO_STEPS步数触发';

-- ============================================================================
-- 6. 紧急联系人表 (contacts)
-- 存储用户设置的紧急联系人信息，支持多种通知方式
-- ============================================================================

CREATE TABLE contacts (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name            VARCHAR(50) NOT NULL,                          -- 联系人姓名
    relation        VARCHAR(50),                                   -- 与用户关系（如：父母、配偶、朋友）
    contact_type    contact_type NOT NULL,                         -- 通知类型：EMAIL/SMS/VOICE_CALL/PUSH
    contact_value   VARCHAR(200) NOT NULL,                         -- 联系方式（邮箱/手机号/推送Token）
    is_enabled      BOOLEAN NOT NULL DEFAULT TRUE,                 -- 是否启用
    priority        INTEGER NOT NULL DEFAULT 1,                    -- 通知优先级（1最高）
    last_notified   TIMESTAMPTZ,                                   -- 上次通知时间（用于限流）
    notify_count    INTEGER NOT NULL DEFAULT 0,                    -- 累计通知次数
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    -- 确保同一用户不会重复添加相同的联系方式
    CONSTRAINT uk_contacts_user_type_value UNIQUE (user_id, contact_type, contact_value)
);

-- 索引：按用户ID查询其所有联系人
CREATE INDEX idx_contacts_user_id ON contacts(user_id);

-- 索引：查询启用的联系人
CREATE INDEX idx_contacts_user_enabled ON contacts(user_id, is_enabled) WHERE is_enabled = TRUE;

-- 索引：按优先级排序
CREATE INDEX idx_contacts_priority ON contacts(user_id, priority);

COMMENT ON TABLE contacts IS '紧急联系人表 - 存储用户的紧急联系人和多种通知方式';
COMMENT ON COLUMN contacts.contact_type IS '通知类型：EMAIL邮件/SMS短信/VOICE_CALL语音电话/PUSH APP推送';
COMMENT ON COLUMN contacts.contact_value IS '联系方式值：邮箱地址、手机号或推送Token';
COMMENT ON COLUMN contacts.priority IS '通知优先级，1为最高，用于控制通知顺序';

-- ============================================================================
-- 7. 通知记录表 (notification_logs)
-- 记录所有发出的通知，用于审计和统计
-- ============================================================================

CREATE TABLE notification_logs (
    id              BIGSERIAL PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    contact_id      BIGINT REFERENCES contacts(id) ON DELETE SET NULL,
    contact_type    contact_type NOT NULL,
    contact_value   VARCHAR(200) NOT NULL,
    message_content TEXT NOT NULL,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING',       -- PENDING/SENT/FAILED/DELIVERED
    error_message   TEXT,                                          -- 发送失败时的错误信息
    sent_at         TIMESTAMPTZ,
    delivered_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 索引：按用户查询通知历史
CREATE INDEX idx_notification_logs_user ON notification_logs(user_id, created_at DESC);

-- 索引：按状态查询（用于重试失败的通知）
CREATE INDEX idx_notification_logs_status ON notification_logs(status) WHERE status IN ('PENDING', 'FAILED');

COMMENT ON TABLE notification_logs IS '通知记录表 - 记录所有发出的紧急联系人通知';

-- ============================================================================
-- 8. 创建分区管理函数
-- 用于自动创建未来分区的存储过程
-- ============================================================================

CREATE OR REPLACE FUNCTION create_check_in_logs_partition(
    p_year INTEGER,
    p_month INTEGER
) RETURNS VOID AS $$
DECLARE
    partition_name TEXT;
    start_date TIMESTAMPTZ;
    end_date TIMESTAMPTZ;
BEGIN
    -- 生成分区名称，格式：check_in_logs_YYYY_MM
    partition_name := format('check_in_logs_%s_%s', 
                             p_year, 
                             lpad(p_month::text, 2, '0'));
    
    -- 计算分区时间范围
    start_date := make_timestamptz(p_year, p_month, 1, 0, 0, 0, 'Asia/Shanghai');
    end_date := start_date + interval '1 month';
    
    -- 检查分区是否已存在
    IF NOT EXISTS (
        SELECT 1 FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE c.relname = partition_name AND n.nspname = 'public'
    ) THEN
        -- 创建分区
        EXECUTE format(
            'CREATE TABLE %I PARTITION OF check_in_logs FOR VALUES FROM (%L) TO (%L)',
            partition_name,
            start_date,
            end_date
        );
        RAISE NOTICE '分区 % 创建成功', partition_name;
    ELSE
        RAISE NOTICE '分区 % 已存在，跳过创建', partition_name;
    END IF;
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION create_check_in_logs_partition IS '创建打卡流水表的月度分区，参数：年份和月份';

-- ============================================================================
-- 9. 医院信息表 (扩展功能预留)
-- 用于后续接入一键呼叫医院紧急电话功能
-- ============================================================================

CREATE TABLE hospitals (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,                         -- 医院名称
    city            VARCHAR(50) NOT NULL,                          -- 所在城市
    district        VARCHAR(50),                                   -- 所在区县
    address         VARCHAR(500) NOT NULL,                         -- 详细地址
    emergency_phone VARCHAR(20) NOT NULL,                          -- 急诊电话
    coordinates     POINT,                                         -- 地理坐标（用于就近推荐）
    is_24h          BOOLEAN NOT NULL DEFAULT TRUE,                 -- 是否24小时急诊
    level           VARCHAR(20),                                   -- 医院等级（三甲/二甲等）
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 索引：按城市查询
CREATE INDEX idx_hospitals_city ON hospitals(city);

-- 空间索引：按距离查询最近医院（需要 PostGIS 扩展）
-- CREATE INDEX idx_hospitals_location ON hospitals USING GIST (coordinates);

COMMENT ON TABLE hospitals IS '医院信息表 - 预留扩展功能，支持一键呼叫医院急诊';

-- ============================================================================
-- 10. 性能优化建议 (注释)
-- ============================================================================

/*
【PostgreSQL 性能优化建议】

1. 分区剪枝优化
   查询 check_in_logs 时，WHERE 条件必须包含 check_in_time 的范围：
   
   -- 好的查询 ✓（会触发分区剪枝，只扫描相关分区）
   SELECT * FROM check_in_logs 
   WHERE user_id = 123 
     AND check_in_time >= '2026-01-01' 
     AND check_in_time < '2026-02-01';
   
   -- 差的查询 ✗（会扫描所有分区）
   SELECT * FROM check_in_logs WHERE user_id = 123;

2. 批量插入优化
   使用 COPY 命令或批量 INSERT 减少事务开销：
   INSERT INTO check_in_logs (user_id, check_in_time, source) VALUES
   (1, NOW(), 'MANUAL'),
   (2, NOW(), 'AUTO_STEPS'),
   ...

3. 连接池配置
   推荐使用 PgBouncer，设置：
   - pool_mode = transaction
   - max_client_conn = 10000
   - default_pool_size = 100

4. 分区维护
   - 每月初使用 create_check_in_logs_partition 创建下个月分区
   - 历史数据归档：
     ALTER TABLE check_in_logs DETACH PARTITION check_in_logs_2025_01;
     -- 可选：将旧分区移动到归档表空间或导出备份后删除

5. VACUUM 策略
   分区表的 VACUUM 可以并行进行，每个分区独立：
   VACUUM ANALYZE check_in_logs_2026_01;
*/
