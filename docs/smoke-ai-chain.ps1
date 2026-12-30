$dir = "$env:TEMP\apitest"; New-Item -ItemType Directory -Force -Path $dir > $null
function PostJson($url, $obj) {
    $f = Join-Path $dir ((New-Guid).ToString() + ".json")
    ($obj | ConvertTo-Json -Depth 10 -Compress) | Set-Content -Encoding utf8 -LiteralPath $f
    return (curl.exe -s -m 300 -X POST $url -H "Content-Type: application/json" --data-binary "@$f")
}
function Clip($s, $n) { if ($s.Length -gt $n) { $s.Substring(0, $n) + "...[共" + $s.Length + "]" } else { $s } }

$jd = "岗位：Java 后端开发工程师（校招）。`n职责：使用 Spring Boot + MyBatis 开发 RESTful 接口，对接第三方服务，参与表设计与 SQL 调优。`n要求：熟悉 Java 基础与多线程；熟悉 Spring Boot、MyBatis 能独立联调；熟悉 MySQL 索引优化；有 Vue 与 AI 应用接入经验优先。"

Write-Output "=== 2) W2 岗位匹配 ==="
$m = PostJson "http://localhost:8081/api/match/run" @{ resumeId = 1; jdText = $jd }
Write-Output (Clip $m 900)
Write-Output ""

Write-Output "=== 3) W3 出题 ==="
$g = PostJson "http://localhost:8081/api/interview/generate" @{ resumeId = 1; jdText = $jd }
Write-Output (Clip $g 900)
Write-Output ""

$go = $g | ConvertFrom-Json
$iid = $go.data.interviewId
if (-not $iid) { $iid = $go.data.id }
$qs = $go.data.questions
if ($qs -is [string]) { $qs = $qs | ConvertFrom-Json }
$answers = @()
$i = 0
foreach ($q in $qs) {
    $i++
    $text = if ($q.q) { $q.q } else { [string]$q }
    $ans = switch ($i) {
        1 { "项目里最难的是 PDF 上传后调 AI 工作流报 link dead。原因是七牛测试域名 CDN 还没同步到边缘节点。我加了 HEAD 轮询：最多 8 次、每次间隔 1 秒，确认 200 才提交，之后没再失败。" }
        2 { "我做过 Spring Boot + MyBatis 课程项目，自己建表、写 Mapper、写 Controller，用 Postman 联调；发现 SQL 没走索引导致慢，加了复合索引并改掉 select * 后查询从 200ms 降到 30ms。" }
        3 { "@Transactional 适合多表写操作要一起成功或一起失败的场景。注意点：默认只对 RuntimeException 回滚；同类内部方法调用不走代理导致失效；要配 rollbackFor；事务里别做远程调用或长耗时操作。" }
        4 { "接口版本控制我倾向用 URL 路径带版本，比如 /api/v1/xxx，简单直观、网关好路由；兼容期新旧版本并行，旧版本只修 bug 不加功能，提前在响应头里返回弃用提示和下线时间。" }
        default { "我会先评估影响范围，第一时间同步上级和依赖方，把能拆的部分先交付并在群里同步进度，同时给出新的时间点和补救方案，避免问题到提测才暴露。" }
    }
    $answers += @{ q = $text; answer = $ans }
}

Write-Output "=== 4) W3 评分（" + $answers.Count + " 题）==="
$s = PostJson "http://localhost:8081/api/interview/submit" @{ interviewId = $iid; answers = $answers }
Write-Output (Clip $s 1200)
Write-Output ""

Write-Output "=== 5) 看板统计 ==="
$st = curl.exe -s -m 30 "http://localhost:8081/api/dashboard/stats"
Write-Output (Clip $st 500)
Write-Output ""

Write-Output "=== 6) W4 周报 ==="
$r = PostJson "http://localhost:8081/api/dashboard/report" @{ period = "2026-11-10 ~ 2026-11-16" }
Write-Output (Clip $r 1200)
