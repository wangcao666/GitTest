-- ============================================================
-- vibeCodingDemo 初始化脚本(MySQL 8.x)
-- 说明:开发环境重置脚本,重复执行会删除并重建用户相关表
-- 执行方式:
--   mysql -uroot -p --default-character-set=utf8mb4 -e "source sql/init.sql"
-- ============================================================

CREATE DATABASE IF NOT EXISTS `vibe_coding_demo`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `vibe_coding_demo`;

-- 按外键依赖顺序删除旧表(同时清理历史 sys_user 表)
DROP TABLE IF EXISTS `sys_user_role`;
DROP TABLE IF EXISTS `sys_user_account`;
DROP TABLE IF EXISTS `sys_role`;
DROP TABLE IF EXISTS `sys_user_info`;
DROP TABLE IF EXISTS `sys_user`;

-- ----------------------------
-- 1. 用户信息表:用户身份主体,存储用户名(展示名)及基本信息
-- ----------------------------
CREATE TABLE `sys_user_info`
(
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键,同时作为用户 ID',
    `username`   VARCHAR(50)  NOT NULL COMMENT '用户名(同时作为用户名登录账号)',
    `real_name`  VARCHAR(50)  DEFAULT NULL COMMENT '姓名',
    `phone`      VARCHAR(20)  DEFAULT NULL COMMENT '手机号(同时作为手机号登录账号)',
    `email`      VARCHAR(100) DEFAULT NULL COMMENT '邮箱',
    `enabled`    TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '用户是否启用:1 启用,0 禁用(禁用后所有登录方式及现有登录态全部失效)',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_info_username` (`username`),
    UNIQUE KEY `uk_user_info_phone` (`phone`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='用户信息表';

-- ----------------------------
-- 2. 用户账号表:存储登录账号、MD5 密码与账号类型
--    同一用户可拥有两种登录账号:USERNAME(用户名) / PHONE(手机号)
-- ----------------------------
CREATE TABLE `sys_user_account`
(
    `id`           BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`      BIGINT      NOT NULL COMMENT '用户 ID,关联 sys_user_info.id',
    `account_type` VARCHAR(20) NOT NULL COMMENT '账号类型:USERNAME 用户名,PHONE 手机号',
    `account`      VARCHAR(50) NOT NULL COMMENT '登录账号(用户名或手机号)',
    `password`     CHAR(32)    NOT NULL COMMENT 'MD5 加密后的密码(32 位小写十六进制)',
    `enabled`      TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '是否启用:1 启用,0 禁用',
    `created_at`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_account_type_account` (`account_type`, `account`),
    UNIQUE KEY `uk_user_account_user_type` (`user_id`, `account_type`),
    KEY `idx_user_account_user_id` (`user_id`),
    KEY `idx_user_account_account` (`account`),
    CONSTRAINT `fk_user_account_info` FOREIGN KEY (`user_id`) REFERENCES `sys_user_info` (`id`) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='用户账号表';

-- ----------------------------
-- 3. 角色表
-- ----------------------------
CREATE TABLE `sys_role`
(
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_code`   VARCHAR(50)  NOT NULL COMMENT '角色编码,如 USER / ADMIN',
    `role_name`   VARCHAR(50)  NOT NULL COMMENT '角色名称',
    `description` VARCHAR(200) DEFAULT NULL COMMENT '角色描述',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='角色表';

-- ----------------------------
-- 4. 用户角色关联表:用户与角色多对多
-- ----------------------------
CREATE TABLE `sys_user_role`
(
    `id`         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`    BIGINT   NOT NULL COMMENT '用户 ID,关联 sys_user_info.id',
    `role_id`    BIGINT   NOT NULL COMMENT '角色 ID,关联 sys_role.id',
    `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
    KEY `idx_user_role_role_id` (`role_id`),
    CONSTRAINT `fk_user_role_info` FOREIGN KEY (`user_id`) REFERENCES `sys_user_info` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='用户角色关联表';

-- ----------------------------
-- 初始化演示数据
-- 密码使用 MD5() 计算:
--   user123  => 6ad14ba9986e3615423dfca256d04e3f
--   admin123 => 0192023a7bbd73250516f069df18b500
-- 每个用户都配置了 USERNAME 与 PHONE 两种登录账号
-- ----------------------------
INSERT INTO `sys_user_info` (`id`, `username`, `real_name`, `phone`, `email`)
VALUES (1, 'user', '普通用户', '13800000001', 'user@example.com'),
       (2, 'admin', '管理员', '13800000002', 'admin@example.com');

INSERT INTO `sys_user_account` (`id`, `user_id`, `account_type`, `account`, `password`, `enabled`)
VALUES (1, 1, 'USERNAME', 'user', MD5('user123'), 1),
       (2, 1, 'PHONE', '13800000001', MD5('user123'), 1),
       (3, 2, 'USERNAME', 'admin', MD5('admin123'), 1),
       (4, 2, 'PHONE', '13800000002', MD5('admin123'), 1);

INSERT INTO `sys_role` (`id`, `role_code`, `role_name`, `description`)
VALUES (1, 'USER', '普通用户', '登录用户的基础角色'),
       (2, 'ADMIN', '管理员', '后台管理角色');

INSERT INTO `sys_user_role` (`user_id`, `role_id`)
VALUES (1, 1),
       (2, 1),
       (2, 2);
