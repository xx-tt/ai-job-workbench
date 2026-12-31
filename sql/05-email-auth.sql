-- 05-email-auth.sql — 阶段②补充：邮箱验证码登录
-- 幂等：可重复执行。MySQL 8。
USE suqian2026;

-- 1) jb_user 增加唯一邮箱列（允许 NULL，NULL 不参与唯一约束，密码登录账号可不绑邮箱）
SET @email_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'suqian2026' AND TABLE_NAME = 'jb_user' AND COLUMN_NAME = 'email');
SET @ddl = IF(@email_exists = 0,
    'ALTER TABLE `jb_user` ADD COLUMN `email` VARCHAR(128) DEFAULT NULL COMMENT ''绑定邮箱（唯一）'' AFTER `nickname`,
        ADD UNIQUE KEY `uk_email` (`email`)',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2) 邮箱验证码表：只存 BCrypt 哈希，5 分钟有效，错 5 次作废
CREATE TABLE IF NOT EXISTS `jb_email_code` (
  `id`            INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `email`         VARCHAR(128)  NOT NULL COMMENT '收件邮箱',
  `code_hash`     VARCHAR(100)  NOT NULL COMMENT 'BCrypt 验证码哈希',
  `purpose`       VARCHAR(16)   NOT NULL DEFAULT 'login' COMMENT '用途：login',
  `attempt_count` INT           NOT NULL DEFAULT 0 COMMENT '错误尝试次数',
  `used`          TINYINT       NOT NULL DEFAULT 0 COMMENT '0=未使用 1=已使用/作废',
  `sender_ip`     VARCHAR(64)   DEFAULT NULL COMMENT '发起发送的来源 IP（限额与审计用）',
  `expire_time`   DATETIME      NOT NULL COMMENT '过期时间（发送后 5 分钟）',
  `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_email_time` (`email`, `create_time`),
  KEY `idx_ip_time` (`sender_ip`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='邮箱验证码';
