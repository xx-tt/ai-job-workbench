-- =============================================================
-- AI 智能求职工作台 · v2.0 增强：Prompt 评测台 + LLM 调用审计
-- 执行：mysql -h127.0.0.1 -uroot -p suqian2026 < sql/03-prompt-lab-seed.sql
-- 幂等：CREATE TABLE IF NOT EXISTS + INSERT IGNORE，可重复执行
-- =============================================================

-- 10. Prompt 版本：记录每个场景的提示词模板与输出字段契约
CREATE TABLE IF NOT EXISTS `jb_prompt_version` (
  `id`              INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scene`           VARCHAR(16)   NOT NULL COMMENT '场景：W1/W2/W3/W4/W5',
  `version`         VARCHAR(32)   NOT NULL COMMENT '版本号，如 v1.2',
  `title`           VARCHAR(128)  NOT NULL COMMENT '版本说明',
  `system_prompt`   TEXT          COMMENT '系统提示词模板，支持 {{var}} 占位',
  `constraints_json` TEXT         COMMENT '输出契约 JSON（requiredFields / arrayFields / enumFields / rules）',
  `status`          VARCHAR(16)   NOT NULL DEFAULT 'active' COMMENT 'active 启用 / archive 归档',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_scene_version` (`scene`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Prompt 版本与输出契约';

-- 11. 评测用例：含输入上下文、样例输出与期望断言
CREATE TABLE IF NOT EXISTS `jb_prompt_eval_case` (
  `id`              INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scene`           VARCHAR(16)   NOT NULL COMMENT '场景：W1/W2/W3/W4/W5',
  `name`            VARCHAR(128)  NOT NULL COMMENT '用例名称',
  `case_type`       VARCHAR(32)   NOT NULL DEFAULT 'contract' COMMENT 'contract 契约 / hallucination 幻觉 / perspective 视角 / boundary 边界',
  `input_json`      TEXT          COMMENT '输入变量 JSON（用于渲染 Prompt）',
  `sample_output`   MEDIUMTEXT    COMMENT '待评测的模型输出（可为空，评测时调用真实工作流）',
  `expected_json`   TEXT          COMMENT '期望断言 JSON',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_scene` (`scene`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Prompt 评测用例';

-- 12. 评测结果：每次评测逐条落库，支撑通过率与合规率统计
CREATE TABLE IF NOT EXISTS `jb_prompt_eval_run` (
  `id`              INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `version_id`      INT           DEFAULT NULL COMMENT '关联 Prompt 版本',
  `case_id`         INT           DEFAULT NULL COMMENT '关联评测用例',
  `scene`           VARCHAR(16)   DEFAULT NULL COMMENT '场景',
  `passed`          TINYINT       NOT NULL DEFAULT 0 COMMENT '1=通过',
  `compliance_rate` INT           NOT NULL DEFAULT 0 COMMENT '字段契约合规率 0-100',
  `issues_json`     TEXT          COMMENT '问题明细 JSON 数组',
  `raw_output`      MEDIUMTEXT    COMMENT '本次输出摘要',
  `cost_ms`         INT           NOT NULL DEFAULT 0 COMMENT '规则评测耗时',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_scene` (`scene`),
  KEY `idx_version` (`version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Prompt 评测记录';

-- 13. LLM 调用审计：每次扣子工作流 / 智能体调用的成本、状态、重试与合规情况
CREATE TABLE IF NOT EXISTS `jb_llm_call_log` (
  `id`              INT           NOT NULL AUTO_INCREMENT COMMENT '主键',
  `scene`           VARCHAR(32)   NOT NULL COMMENT '场景：W1~W5 / assistant / assistant_stream',
  `provider`        VARCHAR(32)   NOT NULL DEFAULT 'coze' COMMENT '提供方',
  `workflow_id`     VARCHAR(64)   DEFAULT NULL COMMENT '工作流或智能体 ID',
  `status`          VARCHAR(16)   NOT NULL COMMENT 'success / failed',
  `retry_count`     INT           NOT NULL DEFAULT 0 COMMENT '重试次数',
  `error_code`      VARCHAR(32)   DEFAULT NULL COMMENT '错误码，如 4024/5000',
  `cost_ms`         INT           NOT NULL DEFAULT 0 COMMENT '耗时毫秒',
  `input_chars`     INT           NOT NULL DEFAULT 0 COMMENT '输入字符数',
  `output_chars`    INT           NOT NULL DEFAULT 0 COMMENT '输出字符数',
  `error_msg`       VARCHAR(512)  DEFAULT NULL COMMENT '错误摘要（已脱敏）',
  `create_time`     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_scene` (`scene`),
  KEY `idx_status` (`status`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='LLM 调用审计日志';

-- -----------------------------
-- 种子数据：5 个场景的 Prompt 版本与字段契约
-- -----------------------------
INSERT IGNORE INTO `jb_prompt_version`
  (`scene`, `version`, `title`, `system_prompt`, `constraints_json`, `status`) VALUES
('W1', 'v1.2', '简历六字段抽取（禁编造 + 纯 JSON）',
 '你是简历信息抽取器。仅依据 {{resume}} 抽取姓名、联系方式、邮箱、教育背景、经历、优势六个字段。只输出 JSON 对象，禁止解释、禁止 Markdown 代码块包裹；找不到的字段填空字符串 ""，绝不编造。',
 '{"requiredFields":["xingming","lianxi","youxiang","beijing","jingli","youshi"],"arrayFields":[],"enumFields":{},"rules":["no_code_fence","pure_json","no_fabrication"]}', 'active'),
('W2', 'v1.1', '简历与 JD 匹配打分（含命中/差距/建议）',
 '你是资深招聘顾问。依据简历 {{resume_text}} 与岗位 {{jd_text}} 输出匹配评估。只输出 JSON：score 为 0-100 整数，level 取 很高/较高/一般/偏低，hit_points 与 gap_points 为非空字符串数组，suggestion 为补强建议。禁止解释与代码块包裹。',
 '{"requiredFields":["score","level","hit_points","gap_points","suggestion"],"arrayFields":["hit_points"],"enumFields":{"level":["很高","较高","一般","偏低"]},"intRange":{"score":[0,100]},"rules":["no_code_fence","pure_json"]}', 'active'),
('W3', 'v1.3', '模拟面试出题与评分（绑定原文防幻觉）',
 '你是面试官。出题阶段必须严格基于 {{resume}} 和 {{jd}}，只输出非空 questions 数组（每题含 question 与 reference），禁止虚构简历中不存在的项目；评分阶段输出 total_score 与 comment。只输出 JSON，禁止代码块包裹。',
 '{"requiredFields":["questions"],"arrayFields":["questions"],"rules":["no_code_fence","pure_json","grounded_in_context"]}', 'active'),
('W4', 'v1.2', '求职周报（求职者第一人称约束）',
 '你以求职者第一人称撰写周报，依据 {{stats_json}} 输出 summary、highlights、todos、risk。highlights 与 todos 必须为非空字符串数组。禁止以 HR / 招聘方视角输出，禁止代码块包裹。',
 '{"requiredFields":["summary","highlights","todos","risk"],"arrayFields":["highlights","todos"],"rules":["no_code_fence","pure_json","first_person"]}', 'active'),
('W5', 'v1.1', '岗位推荐与就业/薪资预测',
 '你是职业规划顾问。依据 {{resume_text}} 输出 recommend_jobs（非空数组）、outlook、salary。推荐岗位必须真实可解释，找不到则输出空字符串，禁止编造公司或薪资。只输出 JSON，禁止代码块包裹。',
 '{"requiredFields":["recommend_jobs","outlook","salary"],"arrayFields":["recommend_jobs"],"rules":["no_code_fence","pure_json","no_fabrication"]}', 'active');

-- -----------------------------
-- 种子数据：评测用例（含真实历史问题的回归用例）
-- -----------------------------
INSERT IGNORE INTO `jb_prompt_eval_case`
  (`scene`, `name`, `case_type`, `input_json`, `sample_output`, `expected_json`) VALUES
('W1', '六字段完整抽取', 'contract',
 '{"resume":"示例候选人，人工智能本科，电话138****0000，邮箱[已脱敏]，主修机器学习，独立完成AI求职工作台"}',
 '{"xingming":"示例候选人","lianxi":"138****0000","youxiang":"[已脱敏]","beijing":"人工智能本科","jingli":"独立完成AI求职工作台","youshi":"机器学习基础"}',
 '{"minCompliance":100}'),
('W1', '代码块包裹违规', 'contract',
 '{"resume":"示例简历内容"}',
 '```json\n{"xingming":"张三","lianxi":"","youxiang":"","beijing":"","jingli":"","youshi":""}\n```',
 '{"expectFail":true,"issueContains":"code_fence"}'),
('W1', '缺少必填字段', 'boundary',
 '{"resume":"只有姓名"}',
 '{"xingming":"李四"}',
 '{"expectFail":true,"issueContains":"missing_field"}'),
('W2', '正常匹配打分', 'contract',
 '{"resume_text":"Spring Boot + Vue3 项目经验","jd_text":"Java 后端开发"}',
 '{"score":86,"level":"较高","hit_points":["Java 后端","Spring Boot"],"gap_points":["分布式经验"],"suggestion":"补充高并发实践"}',
 '{"minCompliance":100}'),
('W2', '分数越界', 'boundary',
 '{"resume_text":"简历","jd_text":"JD"}',
 '{"score":138,"level":"较高","hit_points":["Java"],"gap_points":[],"suggestion":"补强"}',
 '{"expectFail":true,"issueContains":"int_range"}'),
('W3', '出题空数组回归', 'boundary',
 '{"resume":"AI 求职工作台项目","jd":"AI 应用开发"}',
 '{"questions":[]}',
 '{"expectFail":true,"issueContains":"empty_array"}'),
('W3', '虚构项目幻觉回归', 'hallucination',
 '{"resume":"独立完成 AI 求职工作台","jd":"AI 应用开发","grounding_hint":"原文仅包含：AI 求职工作台、Spring Boot、Vue3"}',
 '{"questions":[{"question":"请介绍你在字节跳动实习期间做的推荐系统","reference":"实习经历"}]}',
 '{"expectFail":true,"issueContains":"grounding"}'),
('W4', 'HR 视角违规回归', 'perspective',
 '{"stats_json":"{\"applied\":5}"}',
 '{"summary":"本周共收到5份投递，建议HR尽快安排面试","highlights":["简历匹配度高"],"todos":["筛选候选人"],"risk":"暂无"}',
 '{"expectFail":true,"issueContains":"first_person"}'),
('W4', '第一人称周报', 'contract',
 '{"stats_json":"{\"applied\":5}"}',
 '{"summary":"我本周投递了5个岗位，重点跟进AI应用方向","highlights":["完成了2场模拟面试"],"todos":["补齐RAG实践"],"risk":"回复周期偏长"}',
 '{"minCompliance":100}'),
('W5', '岗位推荐合规', 'contract',
 '{"resume_text":"Java Spring Boot Vue3"}',
 '{"recommend_jobs":[{"title":"Java后端开发","company":"示例科技"}],"outlook":"需求平稳","salary":"12-18K"}',
 '{"minCompliance":100}');
