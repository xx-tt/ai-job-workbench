$dir = "$env:TEMP\apitest3"; New-Item -ItemType Directory -Force -Path $dir > $null
function PostJson($url, $obj) {
    $f = Join-Path $dir (((New-Guid).ToString()) + ".json")
    ($obj | ConvertTo-Json -Depth 10 -Compress) | Set-Content -Encoding utf8 -LiteralPath $f
    return (curl.exe -s -m 300 -X POST $url -H "Content-Type: application/json" --data-binary "@$f")
}

$jd = "岗位：Java 后端开发工程师（校招）。`n职责：使用 Spring Boot + MyBatis 开发 RESTful 接口，对接第三方服务，参与表设计与 SQL 调优。`n要求：熟悉 Java 基础与多线程；熟悉 Spring Boot、MyBatis 能独立联调；熟悉 MySQL 索引优化；有 Vue 与 AI 应用接入经验优先。"

Write-Output "=== W3 出题（补丁后）==="
$g = PostJson "http://localhost:8081/api/interview/generate" @{ resumeId = 1; jdText = $jd }
$go = $g | ConvertFrom-Json
Write-Output ("code=" + $go.code + " msg=" + $go.msg + " interviewId=" + $go.data.interviewId)
$qs = $go.data.questions
if ($qs -is [string]) { $qs = $qs | ConvertFrom-Json }
$i = 0
foreach ($q in $qs) { $i++; Write-Output ("  " + $i + ". [" + $q.type + "] " + $q.q) }
Write-Output ""

Write-Output "=== W4 周报（补丁后）==="
$r = PostJson "http://localhost:8081/api/dashboard/report" @{ period = "" }
$ro = $r | ConvertFrom-Json
Write-Output ("code=" + $ro.code + " msg=" + $ro.msg)
if ($ro.data.report) {
    Write-Output ("period: " + $ro.data.report.period)
    Write-Output ("summary: " + $ro.data.report.summary)
    Write-Output "highlights:"
    ($ro.data.report.highlights | ConvertFrom-Json) | ForEach-Object { Write-Output ("  - " + $_) }
    Write-Output "todos:"
    ($ro.data.report.todos | ConvertFrom-Json) | ForEach-Object { Write-Output ("  - " + $_) }
    Write-Output ("risk: " + $ro.data.report.risk)
} else {
    $t = [string]$r; if ($t.Length -gt 800) { $t = $t.Substring(0,800) }
    Write-Output $t
}
