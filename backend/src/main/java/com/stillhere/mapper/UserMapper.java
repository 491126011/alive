package com.stillhere.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.stillhere.domain.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
