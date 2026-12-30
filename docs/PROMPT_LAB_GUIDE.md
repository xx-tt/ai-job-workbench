# v2.0 大模型应用工程增强说明

> 面向「AI 应用开发 / 大模型应用」方向：把原本散落在 Prompt 文本与运行日志里的经验，
> 升级为**可量化评测 + 可观测审计 + 流式交互 + 日志脱敏**的工程闭环。

## 1. Prompt 输出契约评测台

### 解决的真实问题
W1~W5 五条工作流在联调中反复出现过：模型用 ` ```json ` 包裹输出、字段名漂移、W3 出题返回空数组、
W3 出题虚构简历里不存在的项目、W4 周报跑成 HR 视角。仅靠「在 Prompt 里多写一句」无法验证是否修复，
每次改 Prompt 都要手工点一遍页面。

### 设计
- `jb_prompt_version` 保存每个场景的提示词模板（支持 `{{var}}` 占位）与 `constraints_json` 输出契约；
- `jb_prompt_eval_case` 保存输入变量、样例输出与期望断言（含历史问题的回归用例）；
- `PromptContractValidator` 是纯函数评测引擎，把软约束转成硬校验：

| 校验维度 | 对应约束 | 违规标识 |
|---|---|---|
| 纯 JSON | 禁止解释与代码块包裹 | `code_fence` / `invalid_json` |
| 必填字段 | 字段名严格一致，找不到填空字符串不编造 | `missing_field:<key>` |
| 数组非空 | `hit_points` / `questions` / `highlights` 等不得空数组 | `empty_array:<key>` |
| 枚举与区间 | `level` 四档、`score` ∈ [0,100] | `invalid_enum:<key>` / `int_range:<key>` |
| 幻觉回归 | 输出出现原文包未提及的机构名 | `grounding:<org>` |
| 视角回归 | W4 周报须求职者第一人称 | `first_person:violation` |

- **合规率与通过率分离**：合规率 = 通过字段项 / 总检查项；通过判定还叠加语义违规与用例断言
  （`expectFail` / `minCompliance` / `issueContains`），所以「代码块包裹但字段齐全」会得到
  `合规率 100% + 判定未通过`，便于定位是格式问题还是字段问题。
- 幻觉检测用「受控机构词 + 原文包标识」轻量规则，适合课程项目与回归；生产可替换为 NLI/向量校验，接口不变。

### 双模式
- `sample`（默认）：对用例样例输出做本地规则回归，离线可跑、可进 CI；
- `live`：样例为空时调用真实扣子工作流并校验真实输出；未配置 PAT 或调用失败时自动回退样例并标注 `liveFallbacks`。

## 2. LLM 调用可观测性

`CozeWorkflowService` 与 `AssistantService` 统一把每次调用交给 `LlmCallAuditService`：
记录场景、耗时、成败、退避重试次数、错误码、输入/输出字符数与脱敏后的错误摘要，落 `jb_llm_call_log`。

**双写策略**：先写进程内 100 条环形缓冲，再「尽力而为」落库；审计失败不影响主业务，
数据库暂不可用时「AI 调用监控」页仍能从缓冲展示最近调用与统计。

「AI 调用监控」页展示：按场景调用量与成功率（ECharts 双轴）、错误码分布（4024 限流 / 5000 临时故障）、
最近调用明细与缓存命中率。

## 3. SSE 流式助手

`POST /assistant/stream` 返回 `text/event-stream`：扣子 `/v3/chat` 以 `stream=true` 打开流式连接，
后端逐行解析 `data:` 事件，把 `role=assistant & type=answer` 的内容以 `event: delta` 推送给前端，
收尾发送 `done`（带 `conversationId` 维持多轮会话）或 `error`。
前端悬浮助手提供「流式 / 轮询」开关，流式模式按行解析逐字上屏，降低首字延迟。

## 4. 软件工程增强

- **日志治理**：`logback-spring.xml` 统一 UTF-8 与按天/大小滚动归档；`LogMaskConverter` 在落盘前掩码手机号、
  邮箱、PAT 与密码；MyBatis 日志从 `StdOutImpl` 改为 `Slf4jImpl`，不再把全量 SQL 与简历正文刷进控制台。
- **TTL 缓存**：`TtlCacheService` 给设置页 12 张表行数统计加 30 秒缓存并统计命中率，避免重复 `count(*)`。
- **自检升级**：版本升至 `2.0.0`，自检项从 5 项增至 6 项（新增 Prompt 评测与调用审计表检查）。
- **测试与 CI**：新增 21 个不依赖数据库的单元测试（契约评测、工作流 JSON 兼容、脱敏、审计降级、评测服务），
  `.github/workflows/ci.yml` 在 push / PR 时自动跑后端单测与前端 `vue-tsc + vite build`。

## 5. 本地复现步骤

```bash
# 1) 建表与种子（在原 01-schema.sql 之后执行）
mysql -h127.0.0.1 -uroot -p suqian2026 < sql/03-prompt-lab-seed.sql

# 2) 后端单测（不需要 MySQL / 扣子 PAT）
cd backend && mvn test -Dtest='!MapperSmokeTest'

# 3) 前端构建
cd frontend && npm ci && npm run build

# 4) 启动后访问
#   /prompt-lab   Prompt 评测台（点「运行评测」即可看到通过率与合规率）
#   /llm-monitor  AI 调用监控
#   /settings     设置与自检（6 项）
```
