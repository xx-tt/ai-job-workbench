# AI 智能求职工作台

> Spring Boot 4.1.2 + Vue3 + Element Plus + 扣子(Coze) AI 工作流｜**v2.4.2**（单页长滚动工作台 + PII 屏蔽 + 真探活自检 + CI）

前端是**单页长滚动工作台**：11 个区块在 `/` 一页内自上而下排开，左侧固定导航按锚点定位（`/#resume`、`/#match` …），旧路径（`/ai-resume` 等）自动重定向到对应锚点。5 条扣子工作流仍是能力底座（下表按工作流编号列出，页面实际顺序见第十六节）：

| 区块 | 锚点 | AI 工作流 | 做什么 |
|---|---|---|---|
| 简历解析 | `/#resume` | W1 简历解析 | 上传 PDF → 扣子文件服务换 `file_id` → 解析 → 六字段入库 |
| 岗位匹配 | `/#match` | W2 岗位匹配 | 简历 + JD → 匹配度 / 命中点 / 差距点 / 补强建议 |
| 模拟面试 | `/#interview` | W3 模拟面试 | `stage=generate` 出题，`stage=score` 逐题评分 |
| 求职周报 | `/#dashboard` | W4 求职周报 | 统计聚合 + AI 周报（总结/亮点/待办/风险） |
| 岗位推荐 | `/#career` | W5 岗位推荐 | 简历 → 推荐方向 / 就业趋势 / 薪资区间 |

其余区块：技能缺口 `/#skill-gap`、JD 模板库 `/#jd-library`、投递追踪 `/#app-track`、数据洞察 `/#analytics`、AI 工程化 `/#ops`（Prompt 评测台 + 调用监控）、系统自检 `/#settings`。

## 界面与截图

前端是单页长滚动工作台（浅色专业风）。下面是本地运行后实拍的界面截图，均取自脱敏展示态：简历库手机号 / 邮箱经 PII 屏蔽，截图不含姓名、联系方式与密钥。

### 首屏导览与实时数据

![首屏导览与实时数据](docs/screenshots/01-overview.png)

### 岗位推荐（W5）

![推荐方向、薪资预测与推荐岗位](docs/screenshots/02-career-recommend.png)

![真实岗位链接与就业 / 薪资预测](docs/screenshots/03-job-links.png)

### JD 模板库

![JD 模板库](docs/screenshots/04-jd-library.png)

> 仓库已脱敏：密钥留空、旧版多页截图（含手机号 / 示例姓名 / 旧界面标注）已移除，仅保留上面 4 张当前界面实拍图。本地运行前请按 [GITHUB_UPLOAD.md](GITHUB_UPLOAD.md) 配置自己的密钥与扣子工作流 ID。

## 一、技术栈

| 位置 | 内容 |
|---|---|
| 后端 | Spring Boot 4.1.2（`starter-webmvc`）+ MyBatis 4.1.0 + MySQL 8.0，端口 **8081** |
| AI | Coze OpenAPI REST 直连（PAT + 新版 `app_id` / `workflow_version` 兼容 + 错误码诊断；保留 coze-api 0.4.2 SDK） |
| 存储 | 扣子文件服务（`/v1/files/upload` 换 `file_id` 直传）；七牛云 qiniu-java-sdk 7.2.28 仅作可选留存，域名失效自动跳过 |
| 前端 | Vue 3.5 + TypeScript + Vite 8 + Element Plus 2.14 + vue-router 5 + pinia 4 + axios，端口 **5173**；单页长滚动工作台（左侧锚点导航 + 滚动高亮） |
| 数据库 | `suqian2026`，表前缀 `jb_` |

## 二、目录

```
ai_job_workbench/
├─ backend/
│  ├─ pom.xml
│  └─ src/main/java/teach/aistar/
│     ├─ AiJobWorkbenchApplication.java
│     ├─ config/     CozeConfig, CozeProperties, CorsConfig
│     ├─ controller/ ResumeController, MatchController, InterviewController, DashboardController, HealthController
│     ├─ service/    CozeWorkflowService, QiniuService, ResumeService, MatchService, InterviewService, DashboardService
│     ├─ mapper/     ResumeMapper, JobMatchMapper, InterviewMapper, WeeklyReportMapper
│     ├─ model/      Resume, JobMatch, Interview, WeeklyReport, Result, WorkflowRunResult
│     ├─ util/       WorkflowJsonUtils
│     └─ handler/    GlobalExceptionHandler
├─ frontend/src/{views,components,router,http,assets}
├─ sql/01-schema.sql
├─ docs/00-项目大纲.md, 01-扣子工作流搭建手册.md
└─ start-backend.bat / start-frontend.bat
```

## 三、启动步骤

1. **建表**（首次；两条都可重复执行）
   ```bat
   mysql -h127.0.0.1 -uroot -p suqian2026 < sql\01-schema.sql
   mysql -h127.0.0.1 -uroot -p suqian2026 < sql\03-prompt-lab-seed.sql
   ```
   > 第二条建 v2.0 的 Prompt 版本、评测用例与调用审计表，并导入 W1~W5 契约与 10 条回归用例。
2. **配置密钥与工作流 ID**：先设置环境变量 `DB_PASSWORD` / `QINIU_ACCESS_KEY` / `QINIU_SECRET_KEY` / `COZE_TOKEN`（见 `.env.example`），再在 `backend/src/main/resources/application.yml` 填入自己的扣子工作流 ID（5 个 `work-flow-*-id`）与 `bot-id`；也可把密钥直接填进本地未纳入版本控制的 `application-local.yml`
3. **启动后端**：双击 `start-backend.bat`，或
   ```bat
   cd backend && mvn spring-boot:run
   ```
4. **启动前端**：双击 `start-frontend.bat`，或
   ```bat
   cd frontend && npm install && npm run dev
   ```
5. 浏览器打开 <http://localhost:5173>

## 四、接口清单

所有接口同时映射 `/xxx` 与 `/api/xxx`（前端走 `/api`，vite 代理会去掉前缀）。
统一返回：`{"code":0,"msg":"ok","data":...}`。

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/health` | 健康检查 |
| POST | `/api/resume/upload` | 上传 PDF（字段名 `files`，可多选），调 W1 解析入库 |
| GET | `/api/resume/list` | 简历库列表 |
| GET | `/api/resume/{id}` | 单份简历 |
| POST | `/api/match/run` | `{resumeId, jdText}` → 调 W2 |
| GET | `/api/match/list` | 匹配记录 |
| POST | `/api/interview/generate` | `{resumeId, jdText}` → 调 W3 `stage=generate` |
| POST | `/api/interview/submit` | `{interviewId, answers:[{q,answer}]}` → 逐题调 W3 `stage=score` 并汇总 |
| GET | `/api/interview/list` | 面试记录 |
| GET | `/api/dashboard/stats` | 看板统计（含周环比、近 7 天 daily、周报份数） |
| POST | `/api/dashboard/report` | `{period}` → 调 W4 生成周报 |
| GET | `/api/dashboard/report/last` | 最近一条周报 |
| DELETE | `/api/dashboard/report/{id}` | 删除一份周报 |
| POST | `/api/career/run` | `{resumeId}` → 调 W5 生成岗位推荐 + 就业/薪资预测 |
| GET | `/api/career/list` | 推荐记录 |
| GET | `/api/career/{id}` | 单条推荐记录 |
| DELETE | `/api/career/{id}` | 删除一条推荐记录 |
| GET | `/api/career/market` | 岗位薪资行情（29 条真实岗位，抓取自 BOSS 公开页 2026-11-19；不联网） |
| GET | `/api/assistant/status` | 站内 AI 助手是否已配置 bot_id |
| POST | `/api/assistant/chat` | `{message, page, conversationId}` → 转扣子智能体（轮询） |
| POST | `/api/assistant/stream` | SSE 流式对话，事件 `ready` / `delta` / `done` / `error` |
| GET | `/api/prompt-lab/overview` | Prompt 版本数、用例数、评测次数、通过率与合规率 |
| GET / POST | `/api/prompt-lab/versions` | 查询 / 新增 Prompt 版本与输出契约 |
| PATCH | `/api/prompt-lab/versions/{id}/status` | 切换版本 active / archive |
| GET / POST | `/api/prompt-lab/cases` | 查询 / 新增评测用例 |
| POST | `/api/prompt-lab/eval?scene=&mode=` | 运行契约评测（`mode=sample` 离线 / `live` 在线）并逐条落库 |
| GET | `/api/prompt-lab/runs` | 评测历史 |
| GET | `/api/llm-monitor/stats` | 调用总量、成功率、平均耗时、重试、错误码分布与最近明细 |
| GET | `/api/llm-monitor/cache` | TTL 缓存命中率与条目数 |

> 删除类接口另含 `/api/resume/{id}`、`/api/match/{id}`、`/api/interview/{id}`。
> 删除简历时会把 `jb_job_match` / `jb_interview` / `jb_career_plan` 的 `resume_id` 置空（`resume_name` 保留），因此历史记录不会指向错人；各列表首列是「序号」，真实主键只以 `ID n` 小字显示在「简历」列。

## 五、工作流参数约定（后端按这个解析）

| 工作流 | 开始节点入参 | 结束节点出参 |
|---|---|---|
| W1 简历解析 | `jianli` : Array\<File\>（七牛 URL 数组） | `output_list` : Array\<Object\>，每项含 `xingming/lianxi/youxiang/beijing/jingli/youshi` |
| W2 岗位匹配 | `resume_text`, `jd_text` : String | `score`(Number), `level`(String), `hit_points`(Array), `gap_points`(Array), `suggestion`(String) |
| W3 模拟面试 | `stage`(generate/score), `resume_text`, `jd_text`, `question`, `answer` | generate → `questions`(Array\<Object\>)；score → `score`, `comment`, `dimensions`(Object), `suggestion` |
| W4 求职周报 | `stats_json` : String, `period` : String | `summary`, `highlights`(Array), `todos`(Array), `risk` |
| W5 岗位推荐 | `resume_text` : String | 一个 JSON 对象：`recommend_jobs`(Array，每项 `job/match_reason/gap/salary`)、`outlook`(行业趋势/岗位需求/竞争程度/建议)、`salary`(区间/参考城市/测算依据)、`job_links`(可选，Array，每项 `job/company/city/salary/url/reason`，由搜索节点产出) |

### 已发布的工作流 id（2026-11-18 实测全部 code=0）

| 工作流 | id | 状态 |
|---|---|---|
| W1 简历解析 | `7708710287435694095` | ✅ 已发布，实测解析成功 |
| W2 岗位匹配 | `7709417727047614498` | ✅ 已发布，实测 73~75 分 |
| W3 模拟面试 | `7709431084246106155` | ✅ 已发布，出题 + 评分双分支可用 |
| W4 求职周报 | `7709426155375804431` | ✅ 已发布，四变量返回正常 |
| W5 岗位推荐 | `7709486089116270643` | ✅ 已发布，实测 3 个岗位 + 薪资区间（cost≈1.6 万 token） |

> 空间 `space_id = 7518253866832805929`；id 一律 19 位，少一位就报 `code=4000`。
> 站内 AI 助手另用智能体 `bot_id = 7709445999970254875`（配置项 `coze.api.bot-id`）。

> 字段名对不上不用返工工作流，改后端 `WorkflowJsonUtils` 的取值 key 即可。

## 六、当前进度

| 阶段 | 状态 |
|---|---|
| 0 准备 | ✅ 环境体检 + 骨架目录 |
| 1 后端骨架 | ✅ `/api/health` 返回 code=0 |
| 2 数据层 | ✅ 4 张表 + 4 个 Mapper（`MapperSmokeTest` 通过） |
| 3 AI 基础层 | ✅ Coze 封装 / 七牛上传 / JSON 兼容工具 |
| 4 四条业务链路 | ✅ 4 组接口，未配置 id 时报错清晰 |
| 5 前端骨架 | ✅ Vite 代理 `/api` 打通，`/api/health` 经代理可访问 |
| 6 四个 AI 页面 | ✅ `npm run build` 通过 |
| 7 联调 | ✅ 四条链路真跑通（W1 解析→W2 打分→W3 出题/评分→W4 周报），四个页面接口经 5173 代理可取数 |
| 8 交付 | ✅ README + 启动脚本 + 联调脚本（`docs/smoke-*.ps1`）；早期多页截图已随改版移除，当前界面实拍图见「界面与截图」 |
| 9 v2.0 工程增强 | ✅ Prompt 评测台 + LLM 调用监控 + SSE 流式助手 + 日志脱敏 + 39 个单测 + GitHub Actions CI |

### 联调实测记录（2026-11-18）

| 链路 | 结果 |
|---|---|
| W1 上传 sample-resume.pdf | `code=0`，解析出 6 字段入库，简历 id=1，fileUrl 落七牛 |
| W2 岗位匹配（Java 后端 JD） | `code=0`，score=75 / level=较高 / 5 命中点 / 3 差距点 |
| W3 出题 | `code=0`，5 题（2 项目 + 2 技术 + 1 行为） |
| W3 评分（5 题逐题调用） | `code=0`，单题 20~60 分，总分均值 34，四维 dimensions 齐全 |
| W4 周报 | `code=0`，summary/highlights(3)/todos(3)/risk 全部生成并入库 |

已知问题与已做处理：

1. ~~W3 出题虚构简历里没有的项目~~ → **已修复**：根因是出题节点的用户提示词没引用 `{{resume}}`/`{{jd}}`，模型看不到简历。补上变量后 5 题全部点名「AI 简历解析与岗位匹配系统」。后端另加了「简历原文包标识 + 一次重试」兜底（`InterviewService.GROUNDING_HINT`）。
2. ~~W4 视角跑成 HR~~ → **已修复**：在系统提示词里加了「求职者本人第一人称」约束，输出已变为「我上传 1 份简历…」。
3. 出题偶发返回空数组（模型没按 JSON 输出），后端已自动重试一次，仍失败才报 503。
4. 接口直接返回的新增对象 `createTime` 为 null（插入语句未回填，列表查询不受影响）。

## 七、页面功能补全

| 改动 | 说明 |
|---|---|
| 面试页历史表新增「操作」列 | 进行中 → **继续作答**（把题目和已填答案载回作答区）；已完成 → **查看详情**（回显逐题评分、总分、四维） |
| 新增第五页「AI 岗位推荐」 | 选简历 → W5 → 推荐岗位三卡 + 就业预测 + 薪资预测 + 岗位行情滚动条 + 推荐历史 |
| 简历解析页 | 顶部三张指标卡（份数 / 平均完整度 / 技能标签数）；简历库新增「完整度」进度条列与「技能标签」列（41 词技能词表自动匹配） |
| 岗位匹配页 | 匹配度仪表盘放大 + 本次分与历史均分对比胶囊 + 「用这份 JD 去模拟面试」（带 resumeId/jd 跳转）+ 命中/缺口元信息行 + 历史表匹配度进度条 |
| 模拟面试页 | 四维表现雷达图（echarts）+ 五维数值胶囊 + 成绩趋势折线（≥2 场才显示）+ 已答 n/共 n 作答进度 |
| 求职看板页 | 卡片周环比箭头 + 近 7 天「投递与面试」双色柱状图 + 下周行动可勾选待办 + 周报份数卡 |
| 岗位推荐页 | 推荐方向 / 薪资区间 / 竞争程度三张指标卡；行情滚动条按推荐岗位高亮同岗位行 |
| 站内 AI 助手 | 右下角悬浮球（372×540 抽屉），接扣子智能体；支持点击页面其他区域 / Esc 自动关闭，`?assistant=1` 可自动展开 |

> 图表统一用 echarts 模块化引入（`echarts/core` + 单图表 + 单组件），避免整包引入把 chunk 撑到 1MB 以上。

以上为改版前的多页界面说明，仅作能力清单留档；当前界面为单页长滚动工作台，旧版多页截图已移除，实拍图见「界面与截图」。

## 八、扩展模块（非 AI 功能页）

| 页面 / 能力 | 路由 | 说明 |
|---|---|---|
| 投递追踪 | `/app-track` | 6 列看板（待投递 / 已投递 / 一面 / 二面 / Offer / 已挂），HTML5 原生拖拽换列；顶部 4 张统计卡（累计投递 / Offer 转化率 / 在面场次 / 已挂）；渠道分布 chips + 全量表格视图（操作列吸附右侧）；弹窗可关联简历、填渠道薪资日期备注 |
| JD 库 | `/jd-library` | 左列表 + 右编辑器；搜索、复制正文、「去岗位匹配」/「去模拟面试」带 JD 跳转 |
| 技能缺口 | `/skill-gap` | 聚合所有岗位匹配的 `gap_points`，按文本归一化去重后计数；勾选即持久化（`jb_skill_gap`），按高频/重复/偶发分级 |

新增表（DDL 已追加进 `sql/01-schema.sql`）：

| 表 | 关键字段 |
|---|---|
| `jb_jd_library` | title / company / tags / content / create_time / update_time，`idx_title` |
| `jb_application` | resume_id / resume_name / company / job_title / stage / channel / salary / apply_date / note，`idx_stage`、`idx_company` |
| `jb_skill_gap` | name（唯一键）/ done / update_time |

新增接口：

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/jd/list?keyword=` | JD 模板列表（标题/公司/正文内存过滤） |
| GET / POST | `/api/jd/{id}`、`/api/jd/save` | 详情 / 新增 |
| PUT / DELETE | `/api/jd/{id}` | 修改 / 删除 |
| GET | `/api/application/list?stage=` | 投递列表（可按阶段过滤） |
| GET | `/api/application/stats` | total / stages[] / offerRate / channels[] |
| GET / POST | `/api/application/{id}`、`/api/application/save` | 详情 / 新增 |
| PUT | `/api/application/{id}`、`/api/application/{id}/stage?stage=` | 修改 / 拖拽换阶段 |
| DELETE | `/api/application/{id}` | 删除 |
| GET | `/api/skill/gaps` | total / doneCount / pendingCount / items[{name,count,done,from}] |
| POST | `/api/skill/toggle` | `{name, done}` 勾选持久化（`on duplicate key update`） |

删除联动：删除简历时除原有匹配/面试/职业规划解绑外，新增投递记录 `resume_id` 置空（保留简历名快照，前端标注「简历已删」）。

导航改造：主菜单 5 个 AI 页 + 「更多工具」二级菜单收纳三个非 AI 页；1080px 以下收缩字号间距并隐藏副标题。

## 九、简历模块增强（预览确认 / 在线编辑 / 导出）

| 能力 | 说明 |
|---|---|
| 解析结果先预览 | `POST /api/resume/upload?preview=true`（默认）只解析不入库，返回 `parsed[]`；页面渲染成可编辑表单，逐项核对/改错别字后点「确认入库」 |
| 确认入库 | `POST /api/resume/save`，接收预览页里改好的数组，逐条入库并回填 id |
| 丢弃 | 前端「丢弃本次结果」直接清空预览，不动数据库 |
| 在线编辑 | 简历库「操作」列新增「编辑」，弹窗改姓名/联系方式/邮箱/教育/经历/优势，`PUT /api/resume/{id}` 只更新六个结构化字段，`file_url`、`create_time` 不变 |
| 导出纯文本 | 「导出 → 复制纯文本」，六段式模板，走 `navigator.clipboard`，失败时降级 `execCommand` |
| 导出 PDF | 「导出 → 导出 PDF（打印）」，新窗口渲染简历样式页并调 `window.print()`，浏览器「另存为 PDF」即可，不引第三方库 |
| 简历库列宽 | 去掉「入库时间」列（信息价值低、挤占宽度），技能标签列加宽到 186px，操作列固定 178px，1440 下手表不再横向滚动 |

## 十、匹配页 / 看板页增强

| 改动 | 说明 |
|---|---|
| JD 来源复用 | 匹配页 JD 输入上方新增两个下拉：「从 JD 库选择」（读 `/api/jd/list`）与「复用历史 JD」（从 `/api/match/list` 的 `jdText` 去重生成），选中即回填正文并显示「当前：xxx」；另加「管理 JD 库」跳转 |
| URL 参数回填 | 修掉一个实际断链：JD 库的「去岗位匹配」跳过来时带 `?jd=&title=`，之前页面不读 query 导致 JD 不填；现在 `onMounted` 读取 `jd` / `title` / `resumeId` 并回填 |
| 硬性条件缺口清单 | 结果区把原来的「差距点」段落式列表升级为整行「硬性条件缺口 · N 项」编号清单（逐条核对），底部提供「去技能缺口清单统一勾选」；原来重复展示的「差距点」小卡片已移除 |
| 看板卡片下钻 | 四张统计卡可点击：简历库→`/ai-resume`、岗位匹配→`/ai-match`、模拟面试→`/ai-interview`，周报卡提示当前周期；hover 时显示「查看 →」并轻微上浮 |
| 周报导出 | 周报头部新增「复制 Markdown」「下载 .md」：Markdown 含标题/小结/本周亮点（编号）/下周行动（`- [x]` 反映勾选状态）/风险提示，下载走 Blob + a.download，文件名取周期 |
| 趋势图过渡 | 柱状图补 `animation: true / animationDuration: 700 / animationEasing: cubicOut / animationDelay`，数据刷新时柱子有生长动画 |

顺带修复（本轮检查发现）：Element Plus 2.14.8 的浅色 `el-tag` 只定义了底色与边框，没有定义文字颜色变量，导致面试历史表「已完成」这类标签文字与底色几乎同色。已在 `global.css` 按 primary/success/warning/danger/info 各补一档可读文字色，并保留原来的 plain 加深规则。

## 十一、数据分析页 / 设置自检页 / 全局细节（v1.7.0）

| 改动 | 说明 |
|---|---|
| 数据分析页 `/analytics` | 新增 `GET /api/analytics/summary`：概览卡（简历数 / 匹配次数与均分最高分 / 面试场次与均分 / 可投递率）+ 数据量总览（8 张表行数与占比）+ 匹配分数分档柱图 + 等级分布环图 + 匹配均分走势（双 Y 轴：折线走平均分、柱走次数）+ 面试得分序列（带 80 分参考线）+ 投递阶段漏斗（无数据时显示空态）+ 技能缺口补齐进度与高频缺口 Top 6。全部为后端统计，不调用工作流 |
| 设置与自检页 `/settings` | 新增 `GET /api/system/info` 与 `/api/system/selfcheck`。页面给出服务版本、库名与 `host:3306/库名`、自检结果（5 项：数据库连接、8 张表可读、扣子 5 个工作流 + PAT、七牛 bucket/域名、站内助手 bot）、扣子工作流 ID 表、各表行数、接口清单（按方法配色的 24 条） |
| 空态统一 | 抽出 `components/EmptyState.vue`（内联 SVG 插画 + 标题 + 说明 + 可选按钮），替换投递追踪、JD 库、技能缺口、简历库、看板周报等处零散的 `el-empty`；空态按钮直接带动作（新建 JD / 新增投递 / 去匹配 / 回到上传 / 生成本周周报） |
| 骨架屏统一 | 抽出 `components/TableSkeleton.vue`（灰块流光动画），用于 JD 列表、投递渠道卡、技能缺口列表、简历库、数据分析数据量总览、设置页自检块 |
| 窄屏导航折叠 | 1180px 以下不再硬挤水平菜单，改为「当前页名 + 菜单按钮」，点开右侧抽屉，抽屉里分「主要功能 / 更多工具」两组并高亮当前页；宽屏逻辑不变 |
| 页脚数据版本 | 新增 `components/AppFooter.vue`：显示数据版本 `v1.7.0`、最后刷新时间（取 `/api/system/info` 的 serverTime，失败回落本地缓存/本机时间）、以及「设置与自检」入口 |
| 行情筛选与期望薪资 | 岗位推荐页「近期岗位薪资行情」加城市 / 岗位两个筛选下拉与「我的期望月薪 k」输入；设置期望后每行多出「vs 期望」列（高于期望 Nk / 达到期望 / 差 Nk），筛选后无数据时给出提示而不是空转 |

接口新增（同时暴露 `/x` 与 `/api/x`）：

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/analytics/summary` | 数据分析聚合（overview/scoreBuckets/levelBuckets/matchTrend/interviewPoints/stageFunnel/skill/topGaps/dataDate） |
| GET | `/api/system/info` | 版本、服务时间、Java/OS、库名与连接串（仅 host:port/库）、表行数、扣子与七牛配置 |
| GET | `/api/system/selfcheck` | 5 项自检（含耗时 ms）与汇总 passed/failed/allPassed |

自检过程中修掉的问题：`SystemService.dbName()` 原本用 `lastIndexOf('/')`，被 JDBC 参数里 `serverTimezone=Asia/Shanghai` 的斜杠带偏，页面曾把库名显示成 `Shanghai&allowPublicKeyRetrieval=true`；改为先截掉 `?` 后的查询串再取最后一段，并把连接串收敛成 `localhost:3306/suqian2026`。

## 十二、v2.0.0 大模型应用工程增强

设计细节与复现步骤见 [docs/PROMPT_LAB_GUIDE.md](docs/PROMPT_LAB_GUIDE.md)。

| 增强 | 实现 | 价值 |
|---|---|---|
| Prompt 评测台 `/prompt-lab` | `jb_prompt_version` / `jb_prompt_eval_case` / `jb_prompt_eval_run` + `PromptContractValidator` 纯函数评测引擎 | 把「纯 JSON、字段一致、数组非空、分数区间、不编造、第一人称」转成合规率与通过率，覆盖 W3 空数组/幻觉、W4 视角错位、W1 代码块包裹等 10 条回归用例 |
| AI 调用监控 `/llm-monitor` | `jb_llm_call_log` + `LlmCallAuditService` 双写（100 条内存环形缓冲 + 落库） | 按场景统计调用量、成功率、平均耗时、4024/5000 退避重试与错误码分布；审计故障不影响主业务 |
| SSE 流式助手 | `POST /api/assistant/stream` + 前端悬浮窗流式/轮询开关 | 逐块 `delta` 推送降低首字延迟，`done` 回传 `conversationId` 保持多轮会话 |
| 日志与缓存治理 | `logback-spring.xml` UTF-8 滚动 + `LogMaskConverter` 脱敏 + MyBatis 改 `Slf4jImpl` + `TtlCacheService` 30s 缓存 | 手机号/邮箱/PAT 落盘前掩码，不再把简历正文刷进控制台，设置页 12 张表统计命中缓存 |
| 测试与 CI | 21 个纯单测（v2.0.0 当时，现已扩充到 11 个测试类 / 39 个用例；`mvn test -Dtest='!MapperSmokeTest'`）+ `.github/workflows/ci.yml` | push/PR 自动跑后端单测与前端 `vue-tsc + vite build`；自检项由 5 项扩到 6 项，版本升至 `2.0.0` |

## 十三、v2.1.0 扣子新版接口兼容与诊断

实测发现原 PAT 失效（`/v1/workflow/run` 返回 `4100 authentication is invalid`，`/v3/chat` 返回 `4101`）。接口路径未下线，但平台改版后 PAT 需要绑定空间与 `run` 权限、应用内工作流需要 `app_id`。完整排障见 [docs/05-Coze新版接口兼容与排障.md](docs/05-Coze新版接口兼容与排障.md)。

| 改动 | 实现 |
|---|---|
| REST 直连客户端 | 新增 `CozeApiClient`：不绑定 SDK 版本，按需透传 `app_id` / `workflow_version` / `connector_id` / `is_async`；把 4100/4101/4200/4000 等错误码翻译成中文修复建议并附 `detail.logid` |
| 调用与重试 | `CozeWorkflowService` 仅对 4024 / 5000 / 4404 和网络异常退避重试；鉴权失效直接抛错，不浪费等待；`AssistantService` 复用同一客户端并在 SSE 流中识别错误事件 |
| 一键诊断 | `GET /api/system/coze-diagnose` + 设置页「检测连通性」按钮；命令行运行 `docs/coze-doctor.ps1`（不回显 PAT） |
| 单测 | 新增 `CozeApiClientTest` 与 `CozeWorkflowServiceTest` 共 6 个纯单测，合计 27 个单测通过，前端构建通过；版本升至 `2.1.0` |

## 十四、v2.2.0 简历解析改走扣子 file_id（七牛测试域名失效兜底）

**现象**：W1 调用返回 `code=0`，但解析出的每个字段都是「未提供具体简历内容，无法提取…」；日志里七牛文件 URL 的 HEAD 检测连续 8 次 `Connection refused`。排查确认七牛测试域名已被回收（DNS 解析到 `127.0.0.1`），上传本身仍成功，但扣子无法通过 URL 拉取 PDF，模型只能按空内容作答。

**改法**：

- `CozeApiClient.uploadFile` 调用 `POST /v1/files/upload`（multipart，字段名 `file`）上传 PDF 拿 `file_id`；W1 开始节点参数改为 `jianli: ["{\"file_id\":\"...\"}"]`，与扣子官方「文件数组」示例一致，不再依赖任何公网域名；
- 七牛上传保留为「可选留存」：异常只记 WARN 不阻断解析；`waitUntilAccessible` 遇到连接被拒 / 域名解析失败立即放弃（最多 3 次），不再空等 8 秒；
- 新增 2 个纯单测（multipart 请求体结构、文件名 ASCII 降级），合计 29 个单测通过；版本升至 `2.2.0`。

> 注意：PAT 除 `run` 外还需要勾选 `uploadFile` 权限；`jianli` 若仍传七牛 URL，域名失效时会解析为空。

## 十五、v2.3.0 自检从「配置非空」改成真探活

**问题**：原 6 项自检里，`coze` / `qiniu` / `bot` 三项只是 `isBlank()` 判 yml 有没有填值，一次网络请求都不发（返回的 `ms` 恒为 0）。结果 PAT 被重置、七牛测试域名被回收期间，页面仍然是「6/6 全部通过」，自检失去了预警作用。

**改法**：

- `coze`：先校验 5 个工作流 id + token，再用 `GET /v1/workspaces`（8 秒超时）真实鉴权，失败时带出错误码与修复建议；
- `bot`：bot-id 配置 + 复用同一次 PAT 探针 + 读取 `jb_llm_call_log` 最近一条助手调用，证明「配了且调通过」；
- `qiniu`：配置齐全后再对域名发一次 HEAD（3 秒超时），测试域名被回收会如实标为异常并说明「解析已走扣子 file_id，此项不影响使用」；该项标记为 `optional`，只计入 `warnings`，不影响 `allPassed`（前端显示为黄色提示而非红色失败）；
- `tables`：自检改为实时 `count(*)`，不再复用 30 秒缓存的 `tableCounts()`；
- 新增 `SystemServiceSelfcheckTest`（3 个用例：PAT 失效必红、PAT 有效带出空间数与最近调用、域名不可达必红），单测合计 32 个。

## 十六、v2.4.0 前端改版：单页长滚动工作台

**改动动机**：原来 12 个路由拆成 12 个页面，区块之间来回切、每页都要重新加载，标题区还各自重复；外层导航也只有一排横向菜单，页面与页面之间没有"一条动线"的感觉。

**改法**：

- **单页长滚动**：新增 `views/WorkbenchView.vue` 作为唯一页面，11 个区块按求职动线自上而下排开（简历解析 → 岗位推荐 → JD 库 → 岗位匹配 → 技能缺口 → 模拟面试 → 投递追踪 → 求职周报 → 数据洞察 → AI 工程化 → 系统自检；W 编号呈 W1→W5→W2→W3→W4，按动线而非工作流编号），首屏链路导览与「下一步」都跟随同一顺序；原来的 12 个视图组件原样复用，只是去掉各自的 `page-head`，改由 `components/SectionShell.vue` 统一渲染「序号圆点 + 英文小标 + W 标签 + 标题 + 一句话说明 + 下一步」；
- **首屏**：一句话定位 + 4 个实时 KPI（来自 `/api/analytics/summary`）+ 快捷入口 + 5 条工作流链路卡片（W1~W5 可点击定位）；
- **导航**：`components/AppRail.vue` 左侧固定侧栏（品牌、区块列表、当前区块高亮、版本号），滚动高亮用 `rAF` 节流的滚动探测；窄屏（≤1080px）换成 `components/AppTopbar.vue` 顶部栏 + 目录抽屉；
- **旧路由兼容**：`/ai-resume`、`/ai-match` 等 12 条旧路径在 `router/index.ts` 里重定向到 `/#resume`、`/#match` …，旧书签、文档里的链接仍然可用；
- **跨区块带参**：新增 `utils/handoff.ts`（`scrollToSection` / `sendToMatch` / `sendToInterview`），替代原来的 `?jd=` query 跳转。JD 库「去岗位匹配」、匹配页「用这份 JD 去模拟面试」在同一页内带参滚动 + `watch(seq)` 回填，组件不重挂载；看板卡片下钻、技能缺口空态按钮也改为滚动定位；
- **视觉**：`assets/global.css` 重写设计令牌（主色 `#165dff`、底色 `#f5f7fa`、卡片 12px 圆角、`--el-*` 变量对齐 Element Plus），统一卡片头/表头/按钮/输入框/标签；窄屏下 `.el-col-*` 自动折行；上传拖拽区收紧留白；删除不再使用的 `Nav.vue`、`HelloWorld.vue`、模板残留 `style.css`；
- **删减与补强**：数据洞察去掉与首屏重复的 4 张 KPI 卡（保留数据量总览与 6 张图表）；技能缺口默认只展示前 6 条、其余折叠；设置页在页面挂载时静默自检、不再一进页面就弹「自检通过」；助手页面上下文改为当前滚动区块。

**验证**：`vue-tsc` + `npm run build` 通过；桌面 1440 与窄屏 390 逐区块截图核对（首屏、简历、匹配、技能缺口、JD 库、岗位推荐、模拟面试、投递追踪、求职周报、数据洞察、AI 工程化、系统自检）。

## 十七、v2.4.1 交互动态增强

单页长滚动改版后，页面的"状态变化"需要被看见，因此补了一组围绕滚动与跳转的动效，不新增任何展示型模块。

- **滚动进场**：`directives/motion.ts` 提供 `v-reveal`，用单例 `IntersectionObserver` 在元素进入视口时淡入上移，首屏 KPI、工作流节点、区块标题与正文按 70~110ms 错峰；首屏元素挂载即放行，`ScrollProgress` 的滚动探测里再补一次 `settleReveals()` 兜底，避免后台标签页或 IO 被节流时内容因动效而消失。
- **数字递增**：`v-count` 用 rAF + easeOutCubic 把 KPI 与台账数字从当前值递增到新值，接口数据到达时不是硬跳；`prefers-reduced-motion` 下直接显示终值。
- **进度反馈**：`components/ScrollProgress.vue` 顶部 3px 渐变进度条 + 滚动超过一屏后淡入的「回到顶部」按钮（显示当前 `02 / 11`）；同一次滚动探测还负责 `settleReveals()` 兜底。区块左侧竖线只保留极淡的灰色动线引导、不随进度染色，避免和顶部进度条重复形成第二条「滚动条」。
- **导航联动**：`AppRail` 的高亮底色改为一块会滑动的指示条（0.32s 缓动跟随 active 项，布局未完成时保留旧位置），`SectionShell` 的序号圆点在当前区块点亮；点击任意锚点后 `scrollToSection` 给目标加 1.4s 的 `is-target`，表现为序号圆点扩散光环 + 标题短暂着色，跳转有明确落点。
- **微交互**：主按钮 hover 高光扫过、按钮与工作流卡片按压反馈、KPI 面板跟随鼠标的柔光、工作流链路下方 7s 循环流光带、窄屏目录抽屉条目错峰滑入、Element 按钮 `:active` 下沉。
- **无障碍**：`global.css` 统一响应 `prefers-reduced-motion`，关闭全部动画/过渡/平滑滚动；JS 侧 `prefersReducedMotion()` 同步跳过进场、数字递增与落点动画。

**验证**：`vue-tsc` + `npm run build` 通过；无头 Edge 在 1440 / 390 两种宽度下核对首屏与滚动中部。由于无头浏览器的虚拟时间不推进 CSS 过渡，终态改用 `--force-prefers-reduced-motion` 截图核对：内容完整、顶部进度条与当前区块一致、侧栏指示条/序号圆点/回到顶部按钮同步，左侧动线为淡灰不抢眼。

## 十八、v2.4.2 敏感信息屏蔽与轻量工程优化

**背景**：按 HR / 技术面视角审视后，最现实的两类问题一是「简历里存着真实手机号，但所有读取接口与页面都返回明文」，二是「密钥明文、CORS 全开、无优雅停机」。这一版只做风险低、改动面小的补齐，不引入登录体系或中间件。

### PII 屏蔽：四条出口统一掩码

新增 `util/PiiMasker.java`（手机号 `138****5678`、邮箱 `xi***@test.com`、身份证 `前6 + ******** + 后4`，与 `SensitiveLogMasker` 复用同一套规则，避免日志与展示面两套口径），配合 `config/PiiProperties.java` 开关：

| 出口 | 处理 |
|---|---|
| 接口返回 | `/resume/list`、`/resume/{id}`、`/resume/save`、`PUT /resume/{id}` 由 `ResumeService.maskOut*` 返回脱敏副本，落库与内部业务仍用原文 |
| 页面展示 | 简历库表格、复制纯文本、打印导出 PDF 用 `utils/pii.ts` 再做一次幂等兜底；匹配页与推荐页的简历摘要因读取同一接口自动受益 |
| 调试信息 | 上传接口的 `raw` / `rawData`（工作流原始返回含手机号）在后端脱敏后再回传，避免绕过展示层拿明文 |
| 外发大模型 | `CozeWorkflowService.buildRunBody` 是 5 条工作流唯一的对外出口，按 `pii.mask-outbound-text` 递归掩码入参里的 String / List / Map；联系方式对匹配判断无帮助，不影响评分 |

**按需揭示**：`GET /resume/{id}/reveal` 是唯一拿到原文的读取入口，供编辑、核对使用，后端写一条「敏感信息按需揭示：简历 id=…」审计日志（不记字段内容），前端在列表头提供「查看完整信息 / 隐藏敏感信息」切换并提示已记录审计。**防回写**：`ResumeService.update` 用 `PiiMasker.isMasked()` 判断，若提交的是掩码态字段则沿用库中原值，避免「展示脱敏 → 编辑保存 → 138\*\*\*\*5678 写回库」把真实信息洗掉。上传解析的预览结果仍返回原文，因为那是本人刚上传文件的录入态与人工复核闸门，确认入库后的所有读取才脱敏。

### 工程侧补齐

- **密钥外置**：`application.yml` 里的 DB 密码、七牛 AK/SK、扣子 PAT 全部改成 `${DB_PASSWORD:}` / `${QINIU_ACCESS_KEY:}` / `${COZE_TOKEN:}` 占位，通过 `spring.config.import: optional:classpath:application-local.yml` 可选加载本地明文；该文件已被 `.gitignore` 忽略，服务器 / CI 用环境变量注入。日志与 SQL 仍走已有的 logback `%mask` 脱敏。
- **跨域收敛**：`CorsConfig` 从 `allowedOriginPatterns("*") + allowCredentials(true)` 改为白名单 `security.cors.allowed-origins`（默认 `http://localhost:*,http://127.0.0.1:*`）并关闭 `allowCredentials`；端口用 `*` 通配，因为 vite 代理会透传原始 `Origin`，若 5173 被占用自动切到 5174/5175，精确端口白名单会让代理请求被判 403。
- **优雅停机**：`server.shutdown: graceful` + `spring.lifecycle.timeout-per-shutdown-phase: 20s`，工作流在途时不会立刻被切断；健康检查仍用已有的 `/api/health`。
- **数字口径校准**：README 顶部版本号、进度表与 v2.0.0 历史章节里的「21 个单测」统一标注为当时的状态并补充当前值（11 个测试类 / 39 个用例）。

**验证**：新增 `PiiMaskerTest`（4 例）与 `CozeWorkflowServiceTest.maskOutboundPiiWhenEnabled`；`mvn test`、`vue-tsc + vite build` 通过；实测 `/resume/list` 返回掩码、`/reveal` 返回原文、掩码值提交不会覆盖库中原值、CORS 非白名单来源被拒。

**仍未做（诚实划界）**：登录鉴权与 `owner_id` 数据归属、水平越权校验、压测/P95 与 SLO、Docker / CI-CD 部署、Swagger。这些属于「从个人项目到生产系统」的整套约束，不在本版范围内；`reveal` 接口已收敛成唯一明文入口，后续接入鉴权时只需在这一个点上加权限校验。
