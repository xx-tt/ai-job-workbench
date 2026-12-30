# GitHub 上传指南（脱敏版）

本目录 `ai_job_workbench_github` 是从原项目复制出的**已脱敏、可直接上传 GitHub** 的干净版本；原项目 `ai_job_workbench` 未做任何修改，可继续本地使用。

---

## 0. 上传前最重要的一步：先轮换密钥 ⚠️

即使已经把密钥从文件里删掉，**旧密钥此前在明文文件里存在过，仍视为已泄露**。请先到对应平台重置：

| 平台 | 需要重置的内容 |
|---|---|
| 扣子 Coze 开放平台 | 个人访问令牌 PAT（`COZE_TOKEN`） |
| 七牛云 | AccessKey / SecretKey（`QINIU_ACCESS_KEY` / `QINIU_SECRET_KEY`） |
| 本机 MySQL | root 密码（`DB_PASSWORD`） |

> 顺序必须是「先重置 → 再上传」。GitHub 公开仓库里的密钥会被自动化爬虫在几分钟内扫走。

---

## 1. 本副本做了哪些脱敏

| 处理 | 具体文件 |
|---|---|
| **密钥留空** | `backend/src/main/resources/application.yml`：数据库密码、七牛 AK/SK、扣子 PAT 全部改为 `${环境变量:}` 空默认值；`docs/debug-w3-generate.ps1` 第 1 行 PAT 置空 |
| **明文密码清除** | `README.md`、`sql/01-schema.sql` 的建表命令改为交互式 `-p` |
| **个人信息清除** | `docs/sample-resume.html` 的姓名/电话/邮箱替换为「示例候选人 / 留空」 |
| **删除高风险文件** | `backend/run.log`、`backend/run.err.log`（含简历正文与联系方式）、`docs/sample-resume.pdf`（真实简历 PDF）、`sql/ai_job_workbench.lnk`（含本机路径） |
| **删除含手机号的截图** | `docs/screenshots/1-ai-resume.png`、`5-ai-assistant.png`、`links_fixed.png` |
| **排除依赖与构建产物** | 未复制 `frontend/node_modules`（221 MB）、`frontend/dist`、`backend/target`、`frontend/.vscode` |
| **加强忽略规则** | `.gitignore` 新增 `.env`、`.env.*`、`docs/sample-resume.pdf` |

保留的 5 张截图（`2-ai-match.png`、`3-ai-interview.png`、`4-ai-dashboard.png`、`5-ai-career.png`、`links_realtime.png`）经逐张核对**不含手机号和邮箱**，但含示例姓名「吉尧天 / 石瑶瑶」及简历摘要；如希望完全匿名，可直接删除 `docs/screenshots/` 并在 README 中移除预览图。

> `application.yml` 与 `README.md` 中的扣子工作流 ID / bot_id / space_id 是**作者本人空间的公开 ID，不是密钥**，为保留项目真实记录而保留。别人克隆后需要替换为自己扣子空间的工作流 ID，否则调用会报 `code=4000`。

---

## 2. 本地先配置好，确认能跑（可选但推荐）

### 方式 A：设置环境变量（推荐，不改任何被跟踪的文件）

在项目根目录执行（PowerShell）：

```powershell
$env:DB_PASSWORD="你的MySQL密码"
$env:QINIU_ACCESS_KEY="你的七牛AK"
$env:QINIU_SECRET_KEY="你的七牛SK"
$env:COZE_TOKEN="你的扣子PAT"
```

也可复制 `.env.example` 为 `.env` 填好后，用 IDEA / 启动脚本加载环境变量（`.env` 已被忽略，不会上传）。

### 方式 B：写入本地忽略文件

复制 `backend/src/main/resources/application.yml` 为同目录的 `application-local.yml`，填入真实密钥和工作流 ID；该文件已被 `.gitignore` 忽略。

### 然后启动

```bat
:: 1) 建表（首次）
mysql -h127.0.0.1 -uroot -p suqian2026 < sql\01-schema.sql

:: 2) 一键启动前后端
start-all.bat
:: 浏览器打开 http://localhost:5173
```

若要测试 W1 简历解析，请**自备一份脱敏的简历 PDF** 放到 `docs/sample-resume.pdf` 再上传测试（该路径已加入 `.gitignore`）。

---

## 3. 上传到 GitHub

### 第一步：在 GitHub 网页创建仓库
1. 打开 <https://github.com/new>
2. Repository name 填 `ai-job-workbench`（可自定）
3. **不要**勾选 "Add a README file" / ".gitignore" / "license"（本地已有，避免冲突）
4. 选择 Public（作品集建议公开），点 **Create repository**，复制仓库地址（形如 `https://github.com/你的用户名/ai-job-workbench.git`）

### 第二步：本地初始化并推送

在本目录打开 **Git Bash** 或 **PowerShell**，执行：

```bash
cd /d C:/Users/Administrator/Desktop/ai_job_workbench_github   # Git Bash 用 cd "/c/Users/Administrator/Desktop/ai_job_workbench_github"
git init
git add .
```

**推送前自检**（确认没有密钥、手机号、邮箱、日志被暂存）：

```bash
git status --short
git diff --cached | grep -iE "pat_|sk-[A-Za-z0-9]|password=|access-key:|secret-key:|1[3-9][0-9]{9}|@qq.com|@163.com"
```

第二条命令**没有任何输出**才是正常的；若有输出，先回到对应文件清理，再 `git add`。

```bash
git commit -m "feat: AI 智能求职工作台 - Spring Boot + Vue3 + Coze 工作流"
git branch -M main
git remote add origin https://github.com/你的用户名/ai-job-workbench.git
git push -u origin main
```

刷新 GitHub 仓库页面即可看到 README 顶部的 5 张页面预览图。

### 可选加分项
- 在仓库页点 **Add file → Create new file** 添加 `LICENSE`（如 MIT），作品集更规范；
- 把 GitHub 仓库链接、在线演示截图链接补进简历「项目经历」；
- 若后续本地改了密钥相关文件，提交前重复执行上面的「推送前自检」。

---

## 4. 如果之前已经把含密钥的版本传上去了

重置密钥之后，还需要清除 Git 历史或重建仓库：
- 最省事：删除远程仓库，用本脱敏目录新建仓库重新推送；
- 需保留提交历史：用 `git filter-repo` 或 BFG 清除历史中的敏感文件后强制推送，并告知协作者重新克隆。

---

## 5. 目录速览

```
ai_job_workbench_github/
├─ GITHUB_UPLOAD.md     ← 本文件
├─ .env.example         ← 环境变量模板（值留空）
├─ .gitignore           ← 已强化敏感文件忽略
├─ README.md            ← 含页面预览图与脱敏后的启动说明
├─ start-all.bat / start-backend.bat / start-frontend.bat
├─ backend/             ← 源码 + pom.xml + application.yml（密钥留空）
├─ frontend/            ← 源码与配置（不含 node_modules / dist）
├─ docs/                ← 5 份搭建文档 + 5 张脱敏截图 + 联调脚本 + 示例简历 HTML
└─ sql/                 ← 01-schema.sql、02-seed-job-link.sql
```
