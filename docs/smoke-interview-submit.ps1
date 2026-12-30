$dir = "$env:TEMP\apitest2"; New-Item -ItemType Directory -Force -Path $dir > $null
function PostJson($url, $obj) {
    $f = Join-Path $dir ((New-Guid).ToString() + ".json")
    ($obj | ConvertTo-Json -Depth 10 -Compress) | Set-Content -Encoding utf8 -LiteralPath $f
    return (curl.exe -s -m 300 -X POST $url -H "Content-Type: application/json" --data-binary "@$f")
}

# 取第 1 场面试的题目，按题给答案后提交评分
$detail = curl.exe -s -m 30 "http://localhost:8081/api/interview/1" | ConvertFrom-Json
$qs = $detail.data.questions
if ($qs -is [string]) { $qs = $qs | ConvertFrom-Json }
Write-Output ("题目数：" + $qs.Count)

$answers = @()
$i = 0
foreach ($q in $qs) {
    $i++
    $text = if ($q.q) { $q.q } else { [string]$q }
    if ($q.q -match "Redis|订单") {
        $ans = "这段经历我简历里没有，我如实说：我没做过订单系统和 Redis 相关开发。我做过的是 Spring Boot + MyBatis 的简历解析项目，用七牛做文件存储、扣子工作流做 AI 解析，遇到 CDN 同步延迟用 HEAD 轮询重试解决。Redis 我目前只了解缓存基本用法，还没在项目里落地。"
    }
    elseif ($q.q -match "Spring|事务") {
        $ans = "@Transactional 适合多表写操作要么全成功要么全失败的场景。注意：默认只对 RuntimeException 回滚，需要配 rollbackFor；同类内部方法调用不走代理会失效；事务里避免长耗时和远程调用。我在项目里用它保证简历入库和匹配记录一致性。"
    }
    elseif ($q.q -match "MySQL|索引|分库") {
        $ans = "我做过 MySQL 建表和 SQL 查询。慢查询排查我用 explain 看有没有走索引，把 select * 改成具体字段、给查询条件加复合索引，一个 20 万行的表查询从 200ms 降到 30ms。分库分表我没做过，只了解按用户 id 取模的思路。"
    }
    else {
        $ans = "我会先评估影响范围，第一时间在群里同步上级和依赖方，把能拆的部分先交付，同时给出新的时间点和补救方案，避免问题到提测才暴露。"
    }
    $answers += @{ q = $text; answer = $ans }
}

Write-Output "=== 提交评分（$($answers.Count) 题）==="
$s = PostJson "http://localhost:8081/api/interview/submit" @{ interviewId = 1; answers = $answers }
$t = [string]$s
if ($t.Length -gt 1500) { $t = $t.Substring(0, 1500) + "...[共" + $s.Length + "]" }
Write-Output $t
Write-Output ""

Write-Output "=== 看板统计 ==="
$st = [string](curl.exe -s -m 30 "http://localhost:8081/api/dashboard/stats")
if ($st.Length -gt 600) { $st = $st.Substring(0, 600) + "..." }
Write-Output $st
