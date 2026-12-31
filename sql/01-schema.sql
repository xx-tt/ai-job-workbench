-- =============================================================
-- AI 智能求职工作台 · 建表脚本
-- 库：suqian2026   表前缀：jb_
-- 执行：mysql -h127.0.0.1 -uroot -p<你的DB_PASSWORD> suqian2026 < 01-schema.sql
-- =============================================================

-- 1. 简历库：AI 简历解析工作流的落库表
CREATE TABLE IF NOT EXISTS `jb_resume` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `xingming`    VARCHAR(64)   DEFAULT NULL COMMENT '姓名',
  `lianxi`      VARCHAR(64)   DEFAULT NULL COMMENT '联系方式',
  `youxiang`    VARCHAR(128)  DEFAULT NULL COMMENT '邮箱',
  `beijing`     TEXT          COMMENT '教育背景',
  `jingli`      TEXT          COMMENT '工作/实习经历',
  `youshi`      TEXT          COMMENT '个人优势',
  `file_url`    VARCHAR(512)  DEFAULT NULL COMMENT '七牛云 PDF 公网地址',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_name` (`xingming`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='简历库';

-- 2. 岗位匹配记录：AI 岗位匹配工作流的结果
CREATE TABLE IF NOT EXISTS `jb_job_match` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `resume_id`   INT           DEFAULT NULL COMMENT '关联简历 id',
  `resume_name` VARCHAR(64)   DEFAULT NULL COMMENT '简历姓名（冗余，方便列表展示）',
  `jd_text`     MEDIUMTEXT    COMMENT '岗位 JD 原文',
  `score`       INT           DEFAULT NULL COMMENT '匹配度 0-100',
  `level`       VARCHAR(16)   DEFAULT NULL COMMENT '等级：很高/较高/一般/偏低',
  `hit_points`  TEXT          COMMENT '命中点（JSON 数组字符串）',
  `gap_points`  TEXT          COMMENT '差距点（JSON 数组字符串）',
  `suggestion`  TEXT          COMMENT '补强建议',
  `raw_json`    MEDIUMTEXT    COMMENT '工作流原始返回',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_resume` (`resume_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位匹配记录';

-- 3. 模拟面试：一次面试一行，题目和作答都存 JSON
CREATE TABLE IF NOT EXISTS `jb_interview` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `resume_id`   INT           DEFAULT NULL COMMENT '关联简历 id',
  `resume_name` VARCHAR(64)   DEFAULT NULL COMMENT '简历姓名（冗余）',
  `jd_text`     TEXT          COMMENT '目标岗位 JD',
  `questions`   MEDIUMTEXT    COMMENT '面试题（JSON 数组字符串）',
  `answers`     MEDIUMTEXT    COMMENT '作答记录（JSON 数组字符串）',
  `total_score` INT           DEFAULT NULL COMMENT '总评分 0-100',
  `feedback`    MEDIUMTEXT    COMMENT '评分详情（JSON：comment/dimensions/suggestion）',
  `status`      VARCHAR(16)   NOT NULL DEFAULT 'ongoing' COMMENT '状态：ongoing 进行中 / finished 已完成',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_resume` (`resume_id`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='模拟面试记录';

-- 4. AI 周报
CREATE TABLE IF NOT EXISTS `jb_weekly_report` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `period`      VARCHAR(64)   DEFAULT NULL COMMENT '周期，如 2026-11-10 ~ 2026-11-16',
  `summary`     TEXT          COMMENT '整体总结',
  `highlights`  TEXT          COMMENT '亮点（JSON 数组字符串）',
  `todos`       TEXT          COMMENT '下周待办（JSON 数组字符串）',
  `risk`        VARCHAR(255)  DEFAULT NULL COMMENT '风险提示',
  `stats_json`  TEXT          COMMENT '生成时的统计快照',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 求职周报';

-- 页面5：AI 岗位推荐（岗位推荐 / 就业预测 / 薪资预测）
CREATE TABLE IF NOT EXISTS `jb_career_plan` (
  `id`           INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `resume_id`    INT           DEFAULT NULL COMMENT '简历ID（简历删除后置空）',
  `resume_name`  VARCHAR(64)   DEFAULT NULL COMMENT '简历姓名',
  `jobs_json`    LONGTEXT      COMMENT '推荐岗位列表（JSON 数组）',
  `outlook_json` LONGTEXT      COMMENT '就业预测（JSON 对象）',
  `salary_json`  LONGTEXT      COMMENT '薪资预测（JSON 对象）',
  `market_json`  LONGTEXT      COMMENT '近期就业形势（搜索节点返回，JSON）',
  `links_json`   LONGTEXT      COMMENT '真实岗位链接 job_links（搜索节点返回，JSON 数组）',
  `raw_json`     LONGTEXT      COMMENT '工作流原始返回',
  `create_time`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_resume` (`resume_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI 岗位推荐与预测';
-- 6. JD 库：常用岗位 JD 模板，供岗位匹配 / 模拟面试直接复用
CREATE TABLE IF NOT EXISTS `jb_jd_library` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `title`       VARCHAR(128)  NOT NULL COMMENT '岗位名称',
  `company`     VARCHAR(128)  DEFAULT NULL COMMENT '公司（可空）',
  `tags`        VARCHAR(255)  DEFAULT NULL COMMENT '标签，逗号分隔',
  `content`     MEDIUMTEXT    COMMENT 'JD 正文',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_title` (`title`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='JD 模板库';

-- 7. 投递追踪：一条投递一行，stage 为看板列
CREATE TABLE IF NOT EXISTS `jb_application` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `resume_id`   INT           DEFAULT NULL COMMENT '关联简历 id',
  `resume_name` VARCHAR(64)   DEFAULT NULL COMMENT '简历姓名（冗余）',
  `company`     VARCHAR(128)  NOT NULL COMMENT '公司名称',
  `job_title`   VARCHAR(128)  NOT NULL COMMENT '岗位名称',
  `stage`       VARCHAR(16)   NOT NULL DEFAULT 'to_apply' COMMENT '阶段：to_apply/applied/first/second/offer/rejected',
  `channel`     VARCHAR(32)   DEFAULT NULL COMMENT '投递渠道：Boss/官网/内推/招聘会',
  `salary`      VARCHAR(32)   DEFAULT NULL COMMENT '岗位薪资区间',
  `apply_date`  DATE          DEFAULT NULL COMMENT '投递日期',
  `note`        VARCHAR(512)  DEFAULT NULL COMMENT '备注',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_stage` (`stage`),
  KEY `idx_company` (`company`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='投递追踪';

-- 8. 技能缺口「已补」标记：按技能名去重记录勾选状态
CREATE TABLE IF NOT EXISTS `jb_skill_gap` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `owner_id`    INT           DEFAULT NULL COMMENT '归属用户 id',
  `name`        VARCHAR(255)  NOT NULL COMMENT '技能名（归一化后）',
  `done`        TINYINT       NOT NULL DEFAULT 0 COMMENT '1=已补齐',
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_owner_name` (`owner_id`, `name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='技能缺口勾选状态';

-- 9. 本地真实岗位链接库：搜索插件不可用时，由后端按推荐岗位名做兜底匹配
CREATE TABLE IF NOT EXISTS `jb_job_link` (
  `id`          INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `job_name`    VARCHAR(128)  NOT NULL COMMENT '岗位名称',
  `company`     VARCHAR(128)  DEFAULT NULL COMMENT '公司名称',
  `city`        VARCHAR(32)   DEFAULT NULL COMMENT '城市',
  `salary`      VARCHAR(32)   DEFAULT NULL COMMENT '薪资区间',
  `url`         VARCHAR(512)  NOT NULL COMMENT '岗位详情页链接',
  `tags`        VARCHAR(255)  DEFAULT NULL COMMENT '关键词（逗号分隔），用于匹配',
  `source`      VARCHAR(64)   DEFAULT NULL COMMENT '来源站点',
  `update_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_job` (`job_name`),
  UNIQUE KEY `uk_url` (`url`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='本地真实岗位链接库（兜底用）';

-- 14. 工作台账号：登录 / 注册 / 访客体验（guest 不落库，由 JWT 标识）
CREATE TABLE IF NOT EXISTS `jb_user` (
  `id`            INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`      VARCHAR(64)   NOT NULL COMMENT '登录名',
  `password_hash` VARCHAR(100)  NOT NULL COMMENT 'BCrypt 密码哈希',
  `nickname`      VARCHAR(64)   DEFAULT NULL COMMENT '显示名',
  `email`         VARCHAR(128)  DEFAULT NULL COMMENT '绑定邮箱（唯一）',
  `role`          VARCHAR(16)   NOT NULL DEFAULT 'user' COMMENT '角色：admin / user / guest',
  `status`        TINYINT       NOT NULL DEFAULT 1 COMMENT '1=正常 0=停用',
  `has_password`  TINYINT       DEFAULT NULL COMMENT '是否已设置登录密码：1=是 0=否（验证码自动注册待补设） NULL=存量账号视为有',
  `create_time`   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='工作台账号';

-- 15. 邮箱验证码：只存 BCrypt 哈希，5 分钟有效，错 5 次作废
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

-- 岗位薪资行情（W5 行情区可增删改，按 owner_id 隔离；首次访问自动播种默认行情）
CREATE TABLE IF NOT EXISTS `jb_job_market` (
  `id`          INT           NOT NULL AUTO_INCREMENT,
  `owner_id`    INT           NOT NULL COMMENT '归属账号 id（数据隔离键）',
  `job`         VARCHAR(128)  NOT NULL COMMENT '岗位名称',
  `city`        VARCHAR(32)   NOT NULL COMMENT '城市',
  `salary`      VARCHAR(64)   NOT NULL DEFAULT '面议' COMMENT '月薪区间',
  `status`      VARCHAR(16)   NOT NULL DEFAULT '在招' COMMENT '招聘状态',
  `url`         VARCHAR(512)  NULL COMMENT '岗位来源网址（可选）',
  `create_time` DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME      NULL COMMENT '最近编辑时间',
  PRIMARY KEY (`id`),
  KEY `idx_owner` (`owner_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='岗位薪资行情';
