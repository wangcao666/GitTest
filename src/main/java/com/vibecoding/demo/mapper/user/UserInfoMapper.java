package com.vibecoding.demo.mapper.user;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vibecoding.demo.entity.user.UserInfo;
import org.apache.ibatis.annotations.Mapper;

/**
 * @description: 用户信息 Mapper,继承 MyBatis-Plus 通用 CRUD
 */
@Mapper
public interface UserInfoMapper extends BaseMapper<UserInfo> {
}
