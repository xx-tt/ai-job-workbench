-- 07-password-set.sql — 邮箱验证码自动注册账号的补设密码通道
-- 幂等：可重复执行。MySQL 8。
USE suqian2026;

-- jb_user 增加密码标记列：
--   1 = 已设置登录密码（密码注册 / 已补设）
--   0 = 邮箱验证码自动注册，密码哈希为不可用占位（无法密码登录，登录后可补设）
--   NULL = 本迁移之前的存量账号，视为已有密码
SET @col_exists = (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = 'suqian2026' AND TABLE_NAME = 'jb_user' AND COLUMN_NAME = 'has_password');
SET @ddl = IF(@col_exists = 0,
    'ALTER TABLE `jb_user` ADD COLUMN `has_password` TINYINT DEFAULT NULL COMMENT ''是否已设置登录密码：1=是 0=否（验证码自动注册待补设） NULL=存量账号视为有'' AFTER `status`',
    'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 注意：本迁移之前通过邮箱验证码自动注册的账号（密码哈希为占位）需按实际情况
-- 手动 UPDATE jb_user SET has_password = 0 WHERE ...；全新部署无需处理。
