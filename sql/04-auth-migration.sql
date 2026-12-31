-- =============================================================
-- 04 · 阶段①：账号体系与数据归属迁移（可重复执行）
-- 执行：mysql -h127.0.0.1 -uroot -p suqian2026 < sql/04-auth-migration.sql
-- 内容：
--   1) 新建 jb_user 账号表（BCrypt 密码哈希，角色 admin / user / guest）
--   2) 8 张业务表新增 owner_id 并建索引
--   3) jb_skill_gap 唯一键由 (name) 改为 (owner_id, name)，不同用户勾选互不影响
--   4) 存量数据回填到管理员账号（管理员由应用启动时按 ADMIN_USERNAME / ADMIN_PASSWORD 创建）
-- 说明：新建库直接执行 01-schema.sql 已包含以下结构，再执行本脚本也安全（全程先查 information_schema）
-- =============================================================

CREATE TABLE IF NOT EXISTS `jb_user` (
  `id`            INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`      VARCHAR(64)   NOT NULL COMMENT '登录名',
  `password_hash` VARCHAR(100)  NOT NULL COMMENT 'BCrypt 密码哈希',
  `nickname`      VARCHAR(64)   DEFAULT NULL COMMENT '显示名',
  `role`          VARCHAR(16)   NOT NULL DEFAULT 'user' COMMENT '角色：admin / user / guest',
  `status`        TINYINT       NOT NULL DEFAULT 1 COMMENT '1=正常 0=停用',
  `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工作台账号';

DROP PROCEDURE IF EXISTS jb_auth_add_column;
DROP PROCEDURE IF EXISTS jb_auth_add_index;
DROP PROCEDURE IF EXISTS jb_auth_fix_skill_gap_key;
DROP PROCEDURE IF EXISTS jb_auth_backfill_owner;

DELIMITER $$

CREATE PROCEDURE jb_auth_add_column(IN p_table VARCHAR(64), IN p_column VARCHAR(64), IN p_ddl TEXT)
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND COLUMN_NAME = p_column) THEN
    SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD COLUMN ', p_ddl);
    PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
  END IF;
END$$

CREATE PROCEDURE jb_auth_add_index(IN p_table VARCHAR(64), IN p_index VARCHAR(64), IN p_cols VARCHAR(255))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = p_table AND INDEX_NAME = p_index) THEN
    SET @ddl = CONCAT('ALTER TABLE `', p_table, '` ADD KEY `', p_index, '` (', p_cols, ')');
    PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
  END IF;
END$$

CREATE PROCEDURE jb_auth_fix_skill_gap_key()
BEGIN
  IF EXISTS (SELECT 1 FROM information_schema.STATISTICS
             WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jb_skill_gap' AND INDEX_NAME = 'uk_name') THEN
    ALTER TABLE `jb_skill_gap` DROP INDEX `uk_name`;
  END IF;
  IF NOT EXISTS (SELECT 1 FROM information_schema.STATISTICS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jb_skill_gap' AND INDEX_NAME = 'uk_owner_name') THEN
    ALTER TABLE `jb_skill_gap` ADD UNIQUE KEY `uk_owner_name` (`owner_id`, `name`);
  END IF;
END$$

CREATE PROCEDURE jb_auth_backfill_owner()
BEGIN
  DECLARE v_admin INT DEFAULT NULL;
  SELECT MIN(id) INTO v_admin FROM jb_user WHERE role = 'admin';
  IF v_admin IS NOT NULL THEN
    UPDATE jb_resume       SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_job_match    SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_interview    SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_weekly_report SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_career_plan  SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_jd_library   SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_application  SET owner_id = v_admin WHERE owner_id IS NULL;
    UPDATE jb_skill_gap    SET owner_id = v_admin WHERE owner_id IS NULL;
  END IF;
END$$

DELIMITER ;

-- 1) 8 张业务表加 owner_id（归属账号 id；guest 读接口按演示数据集的归属账号解析）
CALL jb_auth_add_column('jb_resume',        'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_job_match',     'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_interview',     'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_weekly_report', 'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_career_plan',   'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_jd_library',    'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_application',   'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');
CALL jb_auth_add_column('jb_skill_gap',     'owner_id', '`owner_id` INT DEFAULT NULL COMMENT ''归属用户 id'' AFTER `id`');

-- 2) owner_id 索引（与各表原有 resume_id 等索引独立）
CALL jb_auth_add_index('jb_resume',        'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_job_match',     'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_interview',     'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_weekly_report', 'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_career_plan',   'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_jd_library',    'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_application',   'idx_owner', '`owner_id`');
CALL jb_auth_add_index('jb_skill_gap',     'idx_owner', '`owner_id`');

-- 3) 技能缺口勾选状态按用户隔离
CALL jb_auth_fix_skill_gap_key();

-- 4) 存量数据回填到管理员（管理员尚未创建时此处跳过，应用首次启动建好管理员后会自动再回填一次）
CALL jb_auth_backfill_owner();

DROP PROCEDURE IF EXISTS jb_auth_add_column;
DROP PROCEDURE IF EXISTS jb_auth_add_index;
DROP PROCEDURE IF EXISTS jb_auth_fix_skill_gap_key;
DROP PROCEDURE IF EXISTS jb_auth_backfill_owner;
