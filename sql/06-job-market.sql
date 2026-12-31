-- 06: 岗位薪资行情表（W5 行情区改为可增删改，按 owner_id 隔离）
-- 幂等执行：表不存在才建
CREATE TABLE IF NOT EXISTS jb_job_market (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    owner_id    INT          NOT NULL COMMENT '归属账号 id（数据隔离键）',
    job         VARCHAR(128) NOT NULL COMMENT '岗位名称',
    city        VARCHAR(32)  NOT NULL COMMENT '城市',
    salary      VARCHAR(64)  NOT NULL DEFAULT '面议' COMMENT '月薪区间，如 8-12K·13薪',
    status      VARCHAR(16)  NOT NULL DEFAULT '在招' COMMENT '招聘状态，如 在招/停招',
    url         VARCHAR(512) NULL COMMENT '岗位来源网址（可选，前端显示跳转按钮）',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NULL COMMENT '最近编辑时间',
    KEY idx_owner (owner_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '近期岗位薪资行情（登录后首次访问自动播种 29 条默认行情）';
