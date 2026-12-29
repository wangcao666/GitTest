package com.vibecoding.demo.mapper.user;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vibecoding.demo.entity.user.UserAccount;
import org.apache.ibatis.annotations.Mapper;

/**
 * @description: 用户账号 Mapper,继承 MyBatis-Plus 通用 CRUD
 */
@Mapper
public interface UserAccountMapper extends BaseMapper<UserAccount> {
}
