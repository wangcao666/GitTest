package com.vibecoding.demo.mapper.role;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.vibecoding.demo.entity.role.UserRole;
import org.apache.ibatis.annotations.Mapper;

/**
 * @description: 用户角色关联 Mapper,继承 MyBatis-Plus 通用 CRUD
 */
@Mapper
public interface UserRoleMapper extends BaseMapper<UserRole> {
}
