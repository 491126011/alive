package com.stillhere.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stillhere.domain.entity.Contact;
import com.stillhere.domain.enums.ContactType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 紧急联系人 Mapper
 */
@Mapper
public interface ContactMapper extends BaseMapper<Contact> {

    /**
     * 查询用户所有启用的紧急联系人
     * 按优先级排序（1最高）
     * 
     * @param userId 用户ID
     * @return 联系人列表
     */
    @Select("""
            SELECT id, user_id, name, relation, contact_type, contact_value,
                   is_enabled, priority, last_notified, notify_count, created_at, updated_at
            FROM contacts
            WHERE user_id = #{userId} AND is_enabled = TRUE
            ORDER BY priority ASC
            """)
    List<Contact> findEnabledByUser(@Param("userId") Long userId);

    /**
     * 查询用户指定类型的联系人
     * 
     * @param userId 用户ID
     * @param type   联系人类型
     * @return 联系人列表
     */
    @Select("""
            SELECT id, user_id, name, relation, contact_type, contact_value,
                   is_enabled, priority, last_notified, notify_count, created_at, updated_at
            FROM contacts
            WHERE user_id = #{userId} AND contact_type = #{type}::contact_type AND is_enabled = TRUE
            ORDER BY priority ASC
            """)
    List<Contact> findByUserAndType(@Param("userId") Long userId, @Param("type") ContactType type);

    /**
     * 更新联系人最后通知时间和通知次数
     * 
     * @param contactId  联系人ID
     * @param notifiedAt 通知时间
     * @return 更新的行数
     */
    @Update("""
            UPDATE contacts
            SET last_notified = #{notifiedAt},
                notify_count = notify_count + 1,
                updated_at = NOW()
            WHERE id = #{contactId}
            """)
    int updateNotified(@Param("contactId") Long contactId, @Param("notifiedAt") OffsetDateTime notifiedAt);
}
