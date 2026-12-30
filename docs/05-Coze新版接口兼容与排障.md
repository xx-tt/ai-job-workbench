# 扣子（Coze）新版接口兼容与排障指南

> 适用于 v2.1.0+。接口仍是 `https://api.coze.cn/v1/workflow/run` 与 `/v3/chat`，
> 但平台改版后**鉴权与工作流归属**变化，是调用失败的绝大多数原因。

## 一、实测结论（2026-12-30）

对本项目原配置直接发起最小探测：

| 接口 | 返回 | 含义 |
|---|---|---|
| `POST /v1/workflow/run`（W2） | `code=4100, msg="authentication is invalid"` | PAT 已失效 / 被重置 |
| `POST /v3/chat`（站内助手） | `code=4101, msg="The token you entered is incorrect..."` | PAT 无效或权限不匹配 |

**结论：不是接口路径下线，也不是 SDK 版本不兼容，而是 application.yml 里的 PAT 失效。**
平台改版同时引入了新的工作流归属参数（见下），换好 PAT 后如果工作流是在「应用」中重建的，还需要补 `app_id`。

## 二、平台改版后的关键变化

1. **PAT 必须绑定工作空间与权限点**：生成个人访问令牌时要勾选 `Workflow.run` / `Chat` 等权限，
   并显式选择工作流所在工作空间；只勾选账号级权限、没选空间，会报 `4101`。
2. **工作流归属区分**：
   - 空间资源库工作流：只传 `workflow_id` 即可，可选 `workflow_version`（如 `v0.0.5`，留空为最新版本）；
   - 应用内工作流（扣子编程 / TRAE 轻量版新版常见）：必须同时传 `app_id`（URL 中 `project-ide/` 后那串数字）；
   - `app_id` 与 `bot_id` **不可同时传**，否则 `4000`。
3. **工作流必须已发布**：未发布的工作流执行返回 `4200`；改完节点后需要重新发布。
4. **同步超时收紧**：非流式 `/v1/workflow/run` 服务端约 90s 断开，客户端读取超时设为 95s；
   耗时长的场景改用异步 `is_async=true`（仅付费版，否则 `6003`）或流式 `/v1/workflow/stream_run`。
5. **渠道 ID**：默认 `1024`（API 渠道）；若工作流只发布到自定义渠道，需在 `connector-id` 指定。

## 三、三步修复

### 第 1 步：重新生成 PAT

进入扣子控制台 → 头像 / 账号设置 → **个人访问令牌（PAT）** → 新增令牌：

- 权限：勾选 `Workflow.run`、`Bot/Chat` 相关 `run` 权限（如需诊断，可加 `listWorkspace`、`listApp`）
- 生效范围：勾选工作流所在的**工作空间**（本项目旧空间 `7518253866832805929`，如已迁移请选新空间）
- 有效期：按需设置，到期前记得轮换

### 第 2 步：确认工作流 ID / app_id

打开每个工作流的编排页，从 URL 读取：

- `workflow_id`：`workflow=` 后的 19 位数字
- `app_id`：应用编排页 `project-ide/` 后的数字（仅应用内工作流需要；资源库工作流留空）

### 第 3 步：回填配置并验证

在 `backend/src/main/resources/application.yml`（或对应环境变量）更新：

```yaml
coze:
  api:
    base-url: https://api.coze.cn
    token: ${COZE_TOKEN:}            # 新生成的 PAT
    app-id: ${COZE_APP_ID:}          # 应用内工作流必填；资源库工作流留空
    workflow-version: ${COZE_WORKFLOW_VERSION:}  # 资源库版本可选
    connector-id: ${COZE_CONNECTOR_ID:}          # 留空默认 1024
    async-mode: false               # 异步仅付费版支持
    work-flow-resume-id: ...
    work-flow-match-id: ...
    work-flow-interview-id: ...
    work-flow-report-id: ...
    work-flow-career-id: ...
    bot-id: ...
```

验证方式二选一：

```powershell
# 方式 A：命令行一键诊断（不会打印 PAT）
powershell -ExecutionPolicy Bypass -File docs\coze-doctor.ps1
```

```text
# 方式 B：前端页面
设置与自检 → 扣子工作流 → 「检测连通性」
```

诊断分两步：`GET /v1/workspaces` 验 PAT 有效性 → W2 最小入参试跑验 `run` 权限、
工作流发布状态与 `app_id` 是否匹配。后端对应接口 `GET /api/system/coze-diagnose`。

## 四、错误码速查

| code | 含义 | 处理建议 |
|---|---|---|
| 4000 | 请求参数错误 | 核对 19 位 `workflow_id`、开始节点参数名；`app_id` 与 `bot_id` 不要同时传 |
| 4100 | 身份验证无效 | PAT 不正确 / 已过期，重新生成并回填 |
| 4101 | 权限校验未通过 / 令牌错误 | 结合 msg 区分：开通权限并绑定空间，或更换 PAT |
| 4200 | 工作流未发布或不存在 | 发布工作流并核对 `workflow_id` |
| 4404 | 频率限制 | 稍后重试 |
| 4024 | 搜索插件限流 | 代码自动退避重试 2 次 |
| 5000 | 扣子内部临时错误 | 代码自动退避重试 2 次 |
| 6003 | `is_async` 付费功能 | 设 `async-mode: false` |

## 五、代码侧的兼容改造（v2.1.0）

- 新增 `teach.aistar.util.CozeApiClient`：REST 直连，不绑定 SDK 版本；把错误码翻译成可执行的中文修复建议，
  并附带 `detail.logid`，异常继承 `IllegalStateException`，前端直接显示建议而不是「系统异常」。
- `CozeWorkflowService`：改为调用 `/v1/workflow/run`，按需透传 `app_id` / `workflow_version` /
  `connector_id` / `is_async`；仅对 4024 / 5000 / 4404 / 网络异常退避重试，鉴权失败不重试。
- `AssistantService`：复用同一客户端与错误翻译；SSE 流式对话解析首条错误事件并给出提示。
- `SystemService` + `SystemController`：新增 `/api/system/coze-diagnose` 深度诊断，设置页提供按钮。
- 保留 `coze-api` SDK Bean 作为对照，主链路已切换为 REST 直连。
