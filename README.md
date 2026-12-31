# AI 智能求职工作台

> Spring Boot 4.1.2 + Vue 3 + Element Plus + 扣子(Coze) AI 工作流

面向校招求职的 AI 工作台：上传简历后，一条动线完成 **简历解析 → 岗位推荐 → JD 准备 → 岗位匹配 → 技能缺口 → 模拟面试 → 投递追踪 → 求职周报 → 数据洞察 → AI 工程化 → 系统自检**。前端为单页长滚动工作台，11 个区块在 `/` 页内自上而下排开，左侧导航按锚点定位；后端以 5 条扣子工作流为能力底座，所有 AI 调用、评测与审计数据落 MySQL；支持 JWT 账号登录、按账号隔离数据，以及免注册的「一键体验」访客只读模式（每日少量 AI 体验）。

## 功能一览

| 区块 | 锚点 | AI 工作流 | 做什么 |
|---|---|---|---|
| 简历解析 | `/#resume` | W1 简历解析 | 上传 PDF → 扣子文件服务换 `file_id` → 解析 → 预览确认 → 入库 |
| 岗位推荐 | `/#career` | W5 岗位推荐 | 简历 → 推荐方向 / 就业趋势 / 薪资区间 / 真实岗位链接 |
| 岗位匹配 | `/#match` | W2 岗位匹配 | 简历 + JD → 匹配度 / 命中点 / 差距点 / 补强建议 |
| 模拟面试 | `/#interview` | W3 模拟面试 | `stage=generate` 出题，`stage=score` 逐题评分并汇总 |
| 求职周报 | `/#dashboard` | W4 求职周报 | 统计聚合 + AI 周报（总结 / 亮点 / 待办 / 风险） |

扩展能力：JD 模板库、技能缺口清单、投递看板（拖拽换阶段）、数据分析、AI 工程化（Prompt 评测台 + 调用监控）、系统自检与站内 AI 助手。

账号体系：邮箱验证码登录（新邮箱验证通过自动注册，登录后可一键补设密码）+ 用户名密码登录（用户名可用邮箱、BCrypt + JWT，8 张业务表按 `owner_id` 隔离）；访客「一键体验」无需注册即可浏览脱敏演示数据并每日体验 3 次 AI 生成，写操作统一返回 403。

## 界面与截图

界面为浅色专业风的单页长滚动工作台，截图均取自脱敏展示态（简历库手机号 / 邮箱经 PII 屏蔽，不含姓名、联系方式与密钥）。

### 登录与一键体验
![登录与一键体验](docs/screenshots/05-login.png)

### 首屏导览与实时数据
![首屏导览与实时数据](docs/screenshots/01-overview.png)

### 岗位推荐（W5）
![推荐方向、薪资预测与推荐岗位](docs/screenshots/02-career-recommend.png)
![真实岗位链接与就业 / 薪资预测](docs/screenshots/03-job-links.png)

### JD 模板库
![JD 模板库](docs/screenshots/04-jd-library.png)

> 本地运行前请按 [GITHUB_UPLOAD.md](GITHUB_UPLOAD.md) 配置自己的密钥与扣子工作流 ID。

## 技术栈

| 位置 | 内容 |
|---|---|
| 后端 | Spring Boot 4.1.2（`starter-webmvc`）+ MyBatis 4.1.0 + MySQL 8.0，端口 **8081** |
| AI | Coze OpenAPI REST 直连（PAT + 新版 `app_id` / `workflow_version` 兼容 + 错误码诊断） |
| 存储 | 扣子文件服务（`/v1/files/upload` 换 `file_id` 直传）；七牛云仅作可选留存，域名失效自动跳过 |
| 前端 | Vue 3.5 + TypeScript + Vite 8 + Element Plus 2.14 + vue-router 5 + pinia 4 + axios + ECharts，端口 **5173** |
| 数据库 | `suqian2026`，表前缀 `jb_` |

## 目录结构

```
ai_job_workbench/
├─ backend/
│  ├─ pom.xml
│  └─ src/main/java/teach/aistar/
│     ├─ controller/   14 个 REST 控制器（简历/匹配/面试/周报/推荐/助手/JD/投递/技能/评测/监控/分析/系统）
│     ├─ service/      Coze 封装、AI 业务服务、Prompt 评测、调用审计、缓存、系统自检
│     ├─ mapper/       MyBatis Mapper
│     ├─ model/        实体与统一返回体
│     ├─ util/         工作流 JSON 兼容、PII 掩码
│     ├─ config/       Coze / CORS / PII 配置
│     └─ handler/      全局异常处理
├─ frontend/src/
│  ├─ views/           WorkbenchView（单页工作台）与各区块视图
│  ├─ components/      侧栏、区块外壳、滚动进度、空态、表格骨架、AI 助手等
│  ├─ directives/      v-reveal / v-count 动效指令
│  └─ utils/           跨区块跳转、PII 兜底
├─ sql/                01-schema.sql、03-prompt-lab-seed.sql
├─ docs/               工作流搭建、接口排障、Prompt 评测指南等
├─ .github/workflows/  CI（后端单测 + 前端构建）
└─ start-*.bat          启动脚本
```

## 快速开始

1. **建表**（首次；两条都可重复执行）
   ```bat
   mysql -h127.0.0.1 -uroot -p suqian2026 < sql\01-schema.sql
   mysql -h127.0.0.1 -uroot -p suqian2026 < sql\03-prompt-lab-seed.sql
   mysql -h127.0.0.1 -uroot -p suqian2026 < sql\04-auth-migration.sql
   mysql -h127.0.0.1 -uroot -p suqian2026 < sql\05-email-auth.sql
   ```
   > 已有旧库升级时执行 `04-auth-migration.sql` 与 `05-email-auth.sql`（均幂等）：`jb_user` 建表与 `owner_id` 回填、`jb_email_code` 验证码表、`jb_user.email` 唯一列。
2. **配置密钥与工作流 ID**：设置环境变量 `DB_PASSWORD` / `QINIU_ACCESS_KEY` / `QINIU_SECRET_KEY` / `COZE_TOKEN` / `JWT_SECRET` / `ADMIN_PASSWORD`，以及发验证码用的 `MAIL_USERNAME`（QQ 邮箱）与 `MAIL_AUTH_CODE`（授权码，邮箱设置-账户开启 SMTP 服务后生成；留空则验证码走日志模式，打在控制台）（见 `.env.example`），或复制为本地未纳入版本控制的 `application-local.yml`；在 `application.yml` 填入自己扣子空间下的 5 个 `work-flow-*-id` 与 `bot-id`。首次启动若 `jb_user` 为空，会按 `ADMIN_USERNAME` / `ADMIN_PASSWORD` 创建管理员（本地默认 `admin / admin123456`，公网部署务必改掉）
3. **启动后端**：`start-backend.bat`，或 `cd backend && mvn spring-boot:run`
4. **启动前端**：`start-frontend.bat`，或 `cd frontend && npm install && npm run dev`
5. 浏览器打开 <http://localhost:5173>

## 接口清单

所有接口同时映射 `/xxx` 与 `/api/xxx`（前端走 `/api`，vite 代理去掉前缀）；统一返回 `{"code":0,"msg":"ok","data":...}`。

### 认证与账号

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/register` | `{username, password, nickname?}` 注册并返回令牌（用户名 3-24 位字母数字下划线**或直接用邮箱**，密码 8-64 位且需同时包含字母与数字；昵称 3-32 个任意字符） |
| POST | `/api/auth/email-code` | `{email}` 发送邮箱验证码：格式与临时邮箱黑名单校验、60 秒重发冷却、同邮箱每日 10 封 / 单 IP 每日 30 封 |
| POST | `/api/auth/email-login` | `{email, code}` 验证码登录：验证码 5 分钟有效、错 5 次作废；未注册邮箱验证通过后自动创建账号 |
| POST | `/api/auth/set-password` | `{newPassword, oldPassword?}` 补设 / 修改登录密码：验证码注册账号首次设置免验原密码（验证码登录即身份凭证），已设密码改密需验原密码 |
| POST | `/api/auth/login` | `{username, password}` 登录 |
| POST | `/api/auth/demo` | 一键体验：签发访客令牌（只读 + 每日 3 次 AI 体验） |
| GET | `/api/auth/me` | 当前身份；访客额外返回 `guestQuota{limit, remaining}` |
| POST | `/api/auth/logout` | 无状态退出（前端丢弃令牌） |

> 除上述前三个入口与 `/api/health` 外，所有接口都需携带 `Authorization: Bearer <token>`；缺失或过期返回 401，访客写操作 403，AI 体验超配额 429。

### 核心 AI 链路

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/health` | 健康检查 |
| POST | `/api/resume/upload` | 上传 PDF（`files`，可多选）；默认 `preview=true` 只解析不入库，`preview=false` 直接入库 |
| POST | `/api/resume/save` | 预览确认后批量入库 |
| GET | `/api/resume/list`、`/api/resume/{id}` | 简历列表 / 单份简历（返回脱敏副本） |
| GET | `/api/resume/{id}/reveal` | 按需查看明文（写审计日志） |
| PUT / DELETE | `/api/resume/{id}` | 编辑六字段 / 删除（历史记录保留简历名快照） |
| POST | `/api/match/run`、`GET /api/match/list` | W2 匹配 / 记录列表 |
| POST | `/api/interview/generate`、`/api/interview/submit`、`GET /api/interview/list` | W3 出题 / 逐题评分汇总 / 记录 |
| GET | `/api/dashboard/stats`、`/api/dashboard/report/last` | 看板统计 / 最近周报 |
| POST | `/api/dashboard/report`、`DELETE /api/dashboard/report/{id}` | W4 生成周报 / 删除 |
| POST | `/api/career/run`、`GET /api/career/list`、`/api/career/{id}`、`DELETE /api/career/{id}` | W5 推荐 / 历史 / 详情 / 删除 |
| GET / POST / PUT / DELETE | `/api/career/market` | 岗位薪资行情：首次访问自动播种 29 条真实岗位（离线数据），按账号隔离，登录后可增删改（城市/岗位筛选联动，来源网址可配置跳转） |
| GET | `/api/assistant/status` | 站内 AI 助手是否已配置 |
| POST | `/api/assistant/chat`、`/api/assistant/stream` | 助手对话（轮询 / SSE 流式：`ready` `delta` `done` `error`） |

### 扩展工具

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/jd/list?keyword=`、`/api/jd/{id}` | JD 模板列表 / 详情 |
| POST | `/api/jd/save`、`PUT / DELETE /api/jd/{id}` | 新增 / 修改 / 删除 |
| GET | `/api/application/list?stage=`、`/api/application/stats`、`/api/application/{id}` | 投递列表 / 统计 / 详情 |
| POST | `/api/application/save`、`PUT /api/application/{id}`、`PUT /api/application/{id}/stage?stage=`、`DELETE /api/application/{id}` | 新增 / 修改 / 拖拽换阶段 / 删除 |
| GET | `/api/skill/gaps`、`POST /api/skill/toggle` | 技能缺口聚合 / 勾选持久化 |

### 工程化与系统

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/prompt-lab/overview` | Prompt 版本数、用例数、评测次数、通过率与合规率 |
| GET / POST | `/api/prompt-lab/versions`、`PATCH /api/prompt-lab/versions/{id}/status` | Prompt 版本查询 / 新增 / 启停 |
| GET / POST | `/api/prompt-lab/cases` | 评测用例查询 / 新增 |
| POST | `/api/prompt-lab/eval?scene=&mode=`、`GET /api/prompt-lab/runs` | 运行契约评测（`sample` 离线 / `live` 在线）/ 评测历史 |
| GET | `/api/llm-monitor/stats`、`/api/llm-monitor/cache` | 调用量、成功率、耗时、错误码分布 / 缓存命中 |
| GET | `/api/analytics/summary` | 数据分析聚合（全部后端统计，不调工作流） |
| GET | `/api/system/info`、`/api/system/selfcheck`、`/api/system/coze-diagnose` | 版本与配置 / 真探活自检 / 扣子连通性诊断 |

> 删除类接口另含 `/api/match/{id}`、`/api/interview/{id}`；删除简历时会把匹配 / 面试 / 推荐记录中的 `resume_id` 置空（保留 `resume_name`），历史记录不会指向错人。

## 工作流参数约定

| 工作流 | 开始节点入参 | 结束节点出参 |
|---|---|---|
| W1 简历解析 | `jianli`: 文件数组（`[{"file_id":"..."}]`） | `output_list`：每项含 `xingming/lianxi/youxiang/beijing/jingli/youshi` |
| W2 岗位匹配 | `resume_text`, `jd_text` | `score`, `level`, `hit_points`, `gap_points`, `suggestion` |
| W3 模拟面试 | `stage`(generate/score), `resume_text`, `jd_text`, `question`, `answer` | generate → `questions`；score → `score`, `comment`, `dimensions`, `suggestion` |
| W4 求职周报 | `stats_json`, `period` | `summary`, `highlights`, `todos`, `risk` |
| W5 岗位推荐 | `resume_text` | 一个 JSON 对象：`recommend_jobs`、`outlook`、`salary`、`job_links`（搜索节点产出，每项 `job/company/city/salary/url/reason`） |

> 工作流 ID 均为 19 位，少一位会报 `code=4000`；字段名对不上时改后端 `WorkflowJsonUtils` 的取值 key 即可，无需返工工作流。完整搭建步骤见 `docs/01-扣子工作流搭建手册.md` 与 `docs/04-W5搜索节点详细配置.md`。

## 工程亮点

- **单页长滚动工作台**：11 个区块按求职动线排布，左侧固定侧栏 + 滚动高亮；旧版 12 条路由（`/ai-resume` 等）重定向到对应锚点；跨区块带参（JD 库 → 匹配 → 面试）改为同页滚动回填，不重挂载组件；滚动进场、数字递增、导航指示条等动效统一响应 `prefers-reduced-motion`。
- **Prompt 评测与回归**：版本 / 用例 / 评测记录三张表 + 纯函数契约校验器，把「纯 JSON、字段一致、数组非空、分数区间、不编造、第一人称」量化为通过率与合规率，覆盖 W3 空数组、W4 视角错位、W1 代码块包裹等 10 条回归用例，支持 `sample` 离线与 `live` 在线两种模式。
- **LLM 调用治理**：按场景记录调用量、成功率、平均耗时、错误码分布；仅对 `4024 / 5000 / 4404` 与网络异常退避重试，鉴权失败（`4100 / 4101`）直接报错并附修复建议；审计落库失败不影响主业务；TtlCache 缓存看板与设置页统计；日志统一掩码手机号 / 邮箱 / PAT。
- **数据安全**：手机号、邮箱、身份证在接口返回、页面展示、调试信息、外发大模型四条出口统一掩码；`/reveal` 为唯一明文入口并写审计；编辑回写时识别掩码态避免覆盖原值；密钥全部环境变量外置，CORS 改来源白名单，开启优雅停机。
- **账号与数据归属**：BCrypt 密码哈希 + HS256 JWT（JDK 实现，无额外 JWT 依赖）；8 张业务表按 `owner_id` 隔离，Mapper 默认方法统一从登录上下文取归属，任何按 id 读写都带归属条件；访客令牌映射到演示数据集并按会话 + 自然日限制 AI 体验次数。
- **登录与账号安全**：登录失败节流（同「用户名 + IP」15 分钟内失败 10 次锁定，返回 429）；账号不存在与密码错误的响应文案与耗时一致（占位 BCrypt 比对），防用户名枚举；已登录用户在每个请求上回库核验账号状态与角色，停用 / 删除后旧令牌立即失效；签名比较用常量时间算法，登录失败只记用户名与来源 IP（不落密码），默认 JWT 密钥启动时告警。
- **邮箱验证码登录**：验证码只存 BCrypt 哈希、5 分钟有效、错 5 次作废该邮箱全部未使用码，核验失败计入登录节流；格式校验 + 一次性邮箱域名黑名单；SMTP 参数环境变量注入，未配置自动降级为日志模式（验证码打印控制台），本地演示零依赖。
- **补设密码通道**：验证码自动注册的账号密码哈希为不可用占位，`has_password` 标记列区分「未设密码 / 已设密码 / 存量账号」；首次补设免验原密码（验证码登录即身份凭证），改密需验原密码且返回 400 避免误触发前端会话失效逻辑。
- **自检与测试**：`/api/system/selfcheck` 对扣子鉴权、七牛域名、数据库表做真实探活而非只判配置非空；39 个纯单测 + GitHub Actions CI（后端单测 + 前端 `vue-tsc` 与构建）。

## 已知限制

- 账号为本地账号体系（未接第三方 OAuth / 短信验证），未做角色权限细分与操作审计查询页；访客配额存于进程内存，重启清零，多实例部署需改为共享存储。
- 无 Docker / 自动化部署、无压测与 SLO 指标、无 Swagger。
- 扣子工作流 ID 与 `bot_id` 需替换为自己空间下的资源；PAT 需勾选 `run` 与 `uploadFile` 权限。

## 文档

| 文档 | 内容 |
|---|---|
| [docs/00-项目大纲.md](docs/00-项目大纲.md) | 项目背景、模块划分与数据模型 |
| [docs/01-扣子工作流搭建手册.md](docs/01-扣子工作流搭建手册.md) | W1~W5 工作流节点与提示词 |
| [docs/04-W5搜索节点详细配置.md](docs/04-W5搜索节点详细配置.md) | W5 搜索插件、提示词契约与排障记录 |
| [docs/05-Coze新版接口兼容与排障.md](docs/05-Coze新版接口兼容与排障.md) | 新版 OpenAPI 兼容、错误码与诊断脚本 |
| [docs/PROMPT_LAB_GUIDE.md](docs/PROMPT_LAB_GUIDE.md) | Prompt 评测台设计、契约校验与复现步骤 |
| [sql/04-auth-migration.sql](sql/04-auth-migration.sql) | 阶段① 账号与数据归属迁移脚本（幂等） |
| [sql/05-email-auth.sql](sql/05-email-auth.sql) | 邮箱验证码登录迁移脚本（幂等） |
| [sql/06-job-market.sql](sql/06-job-market.sql) | 岗位行情表迁移脚本（幂等，owner_id 隔离） |
| [sql/07-password-set.sql](sql/07-password-set.sql) | 补设密码通道迁移脚本（幂等） |
| [GITHUB_UPLOAD.md](GITHUB_UPLOAD.md) | 脱敏说明与本地配置步骤 |
