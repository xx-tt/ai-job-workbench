$dir = "$env:TEMP\apitest4"; New-Item -ItemType Directory -Force -Path $dir > $null
function PostJson($url, $obj) {
    $f = Join-Path $dir (((New-Guid).ToString()) + ".json")
    ($obj | ConvertTo-Json -Depth 10 -Compress) | Set-Content -Encoding utf8 -LiteralPath $f
    return (curl.exe -s -m 400 -X POST $url -H "Content-Type: application/json" --data-binary "@$f")
}

$answers = @(
    @{ q = "在你参与的AI简历解析与岗位匹配系统课程项目中，你是如何通过HEAD轮询重试机制解决CDN同步延迟导致的PDF简历链接访问不稳定问题的？"; answer = "七牛测试域名上传成功后，CDN 边缘节点有同步延迟，刚拿到的 URL 请求会 404 或报 link dead。我在上传完成后循环发 HEAD 请求，最多 8 次、每次间隔 1 秒，直到返回 200 才把这个 URL 交给扣子工作流解析；超过次数就抛错并提示用户重新上传，避免把死链传下去导致解析失败。" },
    @{ q = "在AI简历解析与岗位匹配系统项目中，你接入Coze AI工作流完成简历结构化解析与岗位匹配打分后，为什么要对其返回结果做转义JSON的二次解析？"; answer = "扣子工作流 run 接口返回的 data 字段是一段被转义过的 JSON 字符串，不是对象，直接取字段拿不到东西。所以先做一次 JSON.parse 变成对象，再用统一的工具类按多个可能的 key 取值，比如 output_list、questions、score，这样即使工作流返回结构变了也不用改业务代码。" },
    @{ q = "结合你使用Spring Boot开发RESTful接口的经验，说说Spring Boot中RESTful接口的设计需要注意哪些核心要点？"; answer = "路径用名词表示资源、用 HTTP 方法表达动作；状态码要有语义，参数错 400、业务失败 503 不要在 500 里混；统一响应体 code/msg/data；入参做校验、异常用全局处理器收敛；上传用 multipart 并处理缺字段的情况；版本号放路径里，避免改接口时打断老客户端。" },
    @{ q = "你在AI简历解析与岗位匹配系统项目中使用MyBatis进行数据操作时，涉及到哪些SQL相关的处理？"; answer = "用注解式 Mapper，insert 用 @Options(useGeneratedKeys) 回填主键；列表查询 order by id desc 保证最新在前；统计用 count 和 round(avg(total_score),0) 并过滤 null，避免未完成的面试把平均分拉成 0；建表时给 resume_id、status 这些查询列加索引，避免全表扫描。" },
    @{ q = "在AI简历解析与岗位匹配系统项目的前端开发中，你是如何实现请求代理转发与错误码统一处理的？"; answer = "vite 里配 proxy，把 /api 前缀转发到 8081 并 rewrite 去掉前缀，避免跨域；axios 实例统一 baseURL=/api、超时 300 秒；响应拦截器里判断后端 code 不等于 0 就弹 ElMessage 提示并 reject，页面只写成功分支的逻辑；上传超过 5 分钟那种长任务靠 300 秒超时兜住。" }
)

Write-Output "=== 提交第 6 场面试评分（$($answers.Count) 题）==="
$s = PostJson "http://localhost:8081/api/interview/submit" @{ interviewId = 6; answers = $answers }
$o = $s | ConvertFrom-Json
Write-Output ("code=" + $o.code + " msg=" + $o.msg + " 总分=" + $o.data.totalScore)
Write-Output ("四维均值: " + ($o.data.dimensions | ConvertTo-Json -Compress))
foreach ($d in $o.data.details) {
    Write-Output ("  " + $d.score + " 分 | " + $d.comment)
}
