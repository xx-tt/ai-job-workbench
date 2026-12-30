$token = ""  # 留空：填入你自己的扣子 PAT 或设环境变量 COZE_TOKEN
$d = "$env:TEMP\w3dbg"; New-Item -ItemType Directory -Force -Path $d > $null

# 从后端取简历原文，拼成 InterviewService 实际发出的 resume_text
$r = (curl.exe -s -m 20 "http://localhost:8081/api/resume/1") | ConvertFrom-Json
$one = $r.data
$plain = "姓名：" + $one.xingming + "`n联系方式：" + $one.lianxi + "`n邮箱：" + $one.youxiang + "`n教育背景：" + $one.beijing + "`n工作经历：" + $one.jingli + "`n个人优势：" + $one.youshi

$hint = "`n`n【出题约束】以上引用块是简历全文，是唯一的事实来源。请严格遵守：" +
 "`n1) 5 道题里至少 3 道必须直接点名引用块中出现过的项目名称或具体技术（例如「AI 简历解析与岗位匹配系统」「七牛云」「扣子工作流」「Spring Boot + MyBatis」「Vue3」）；" +
 "`n2) 不得提及引用块中没有的项目或技术（例如电商、订单、支付、用户管理、Redis、分库分表等），不得假设候选人做过这些；" +
 "`n3) 难度按校招后端岗位：优先问「项目里怎么做的、遇到什么问题、为什么这样选、有什么代价」，不要问「程序运行原理」「变量和循环」这类课本级基础题。" +
 "`n正确示例：简历写了「接入七牛云存储 PDF，用 HEAD 轮询解决 CDN 同步延迟」，应问「你是怎么判断问题出在 CDN 同步延迟的？为什么用轮询而不是别的方式？」" +
 "`n错误示例：简历里没有用户管理系统，就不能问「你在用户管理系统中如何做密码加密」。"

$resumeText = "【简历原文开始】`n" + $plain + "`n【简历原文结束】" + $hint

$body = @{
    workflow_id = "7709431084246106155"
    parameters  = @{ stage = "generate"; resume_text = $resumeText; jd_text = "岗位：Java 后端开发工程师（校招）。要求熟悉 Spring Boot、MyBatis、MySQL 索引优化，有 Vue 与 AI 应用接入经验优先。"; question = ""; answer = "" }
} | ConvertTo-Json -Depth 5 -Compress

$f = Join-Path $d "w3gen.json"
$body | Set-Content -Encoding utf8 -LiteralPath $f
$raw = curl.exe -s -m 150 -X POST "https://api.coze.cn/v1/workflow/run" -H "Authorization: Bearer $token" -H "Content-Type: application/json" --data-binary "@$f"
$o = $raw | ConvertFrom-Json
"code=" + $o.code + " msg=" + $o.msg
"data(raw)=" + $o.data
