package teach.aistar.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.alibaba.fastjson2.JSONObject;
import teach.aistar.config.CozeProperties;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.CozeApiClient;
import teach.aistar.util.CozeApiClient.CozeApiException;

import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 设置 / 自检页的数据来源：
 *  - info()：应用与配置概览（版本、库名、各表行数、外部依赖是否配置）
 *  - selfcheck()：逐项自检，每项都落到真实 I/O（SQL / 扣子鉴权接口 / 七牛域名 HEAD），
 *    不做「配置非空即通过」的表面判断：数据库探针、12 张表实时行数、Prompt 种子数据、
 *    PAT 实时鉴权、七牛域名连通性、助手 bot 配置与鉴权
 * 只读，不做任何写入（除诊断接口内的一次最小工作流试跑）
 */
@Service
public class SystemService {

    private static final Logger log = LoggerFactory.getLogger(SystemService.class);

    /** 项目版本号，随功能迭代手动递增，和 README 的版本记录保持一致 */
    public static final String VERSION = "2.4.2";

    private static final List<String> TABLES = List.of(
            "jb_resume", "jb_job_match", "jb_interview", "jb_weekly_report", "jb_career_plan",
            "jb_jd_library", "jb_application", "jb_skill_gap",
            "jb_prompt_version", "jb_prompt_eval_case", "jb_prompt_eval_run", "jb_llm_call_log"
    );

    private final JdbcTemplate jdbcTemplate;
    private final CozeProperties cozeProperties;
    private final TtlCacheService cacheService;
    private final CozeApiClient cozeApiClient;
    private final CozeWorkflowService cozeWorkflowService;

    @Value("${spring.datasource.url}")
    private String datasourceUrl;

    @Value("${qiniu.bucket}")
    private String qiniuBucket;

    @Value("${qiniu.domain}")
    private String qiniuDomain;

    @Value("${qiniu.access-key}")
    private String qiniuAccessKey;

    public SystemService(JdbcTemplate jdbcTemplate, CozeProperties cozeProperties, TtlCacheService cacheService,
                         CozeApiClient cozeApiClient, CozeWorkflowService cozeWorkflowService) {
        this.jdbcTemplate = jdbcTemplate;
        this.cozeProperties = cozeProperties;
        this.cacheService = cacheService;
        this.cozeApiClient = cozeApiClient;
        this.cozeWorkflowService = cozeWorkflowService;
    }

    /** 配置与版本概览 */
    public Map<String, Object> info() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("app", "AI 智能求职工作台");
        data.put("version", VERSION);
        data.put("serverTime", LocalDateTime.now().withNano(0).toString());
        data.put("javaVersion", System.getProperty("java.version"));
        data.put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        data.put("dbUrl", hostAndDb(datasourceUrl));
        data.put("dbName", dbName(datasourceUrl));
        data.put("tables", tableCounts());
        data.put("coze", cozeInfo());
        data.put("qiniu", qiniuInfo());
        data.put("cache", cacheService.stats());
        return data;
    }

    /** 逐项自检（每项都真实探活，不再有「配置非空即绿」的假绿灯） */
    public Map<String, Object> selfcheck() {
        TokenProbe probe = probeCozeToken();
        List<Map<String, Object>> items = new ArrayList<>();
        items.add(checkDatabase());
        items.add(checkTables());
        items.add(checkPromptLab());
        items.add(checkCoze(probe));
        items.add(checkQiniu());
        items.add(checkBot(probe));

        // 只有必检项计入 passed / allPassed；可选留存类（如七牛）失败只算提示，不把整页判红
        List<Map<String, Object>> required = items.stream()
                .filter(i -> !Boolean.TRUE.equals(i.get("optional")))
                .toList();
        int passed = (int) required.stream().filter(i -> Boolean.TRUE.equals(i.get("ok"))).count();
        int warnings = (int) items.stream()
                .filter(i -> Boolean.TRUE.equals(i.get("optional")) && !Boolean.TRUE.equals(i.get("ok")))
                .count();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("version", VERSION);
        data.put("checkedAt", LocalDateTime.now().withNano(0).toString());
        data.put("items", items);
        data.put("total", required.size());
        data.put("passed", passed);
        data.put("failed", required.size() - passed);
        data.put("warnings", warnings);
        data.put("allPassed", passed == required.size());
        return data;
    }

    /** 一次自检内共享的 PAT 探针结果，避免扣子项与助手项各打一次接口 */
    private record TokenProbe(boolean ok, int spaces, String detail, String hint, long ms) {
    }

    /**
     * 扣子连通性深度诊断（仅在用户主动点击时调用）：
     * 1) GET /v1/workspaces 验证 PAT 是否有效
     * 2) 用 W2 最小入参试跑一次工作流，验证 run 权限、发布状态与 app_id 是否匹配
     * 只返回错误码、日志 id 与修复建议，绝不回显 PAT。
     */
    public Map<String, Object> diagnoseCoze() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("checkedAt", LocalDateTime.now().withNano(0).toString());
        long start = System.currentTimeMillis();

        if (isBlank(cozeProperties.getToken())) {
            data.put("ok", false);
            data.put("stage", "config");
            data.put("detail", "未配置 coze.api.token");
            data.put("hint", "请填入有效的扣子 PAT（开通 run 权限并绑定工作流所在空间）");
            return data;
        }

        try {
            JSONObject spaces = cozeApiClient.get("/v1/workspaces?page_num=1&page_size=20", Duration.ofSeconds(15));
            int count = spaces.getJSONObject("data") == null || spaces.getJSONObject("data").getJSONArray("items") == null
                    ? 0 : spaces.getJSONObject("data").getJSONArray("items").size();
            data.put("tokenOk", true);
            data.put("spaces", count);
            data.put("tokenDetail", "PAT 有效，可访问 " + count + " 个工作空间");
        } catch (CozeApiException e) {
            data.put("ok", false);
            data.put("stage", "token");
            data.put("code", e.getCode());
            data.put("detail", e.getMessage());
            data.put("hint", e.getHint());
            data.put("ms", System.currentTimeMillis() - start);
            log.warn("扣子 PAT 诊断失败 code={} msg={}", e.getCode(), e.getMsg());
            return data;
        }

        try {
            WorkflowRunResult result = cozeWorkflowService.run(cozeProperties.getWorkFlowMatchId(),
                    Map.of("resume_text", "连通性自检", "jd_text", "连通性自检"));
            data.put("ok", result.isSuccess());
            data.put("stage", "workflow");
            data.put("code", result.getCode());
            data.put("detail", "W2 试运行完成，耗时 " + result.getCost() + "ms"
                    + (result.isSuccess() ? "" : "：" + result.getMsg()));
            data.put("hint", result.isSuccess()
                    ? "PAT、run 权限与工作流发布状态均正常"
                    : CozeApiClient.explain(result.getCode() == null ? -1 : result.getCode(), result.getMsg()));
            data.put("debugUrl", result.getDebugUrl());
        } catch (CozeApiException e) {
            data.put("ok", false);
            data.put("stage", "workflow");
            data.put("code", e.getCode());
            data.put("detail", e.getMessage());
            data.put("hint", e.getHint());
            log.warn("扣子工作流诊断失败 code={} msg={}", e.getCode(), e.getMsg());
        } catch (RuntimeException e) {
            data.put("ok", false);
            data.put("stage", "workflow");
            data.put("detail", trim(e.getMessage()));
            data.put("hint", "检查 workflow_id / app_id 配置，或稍后重试");
        }
        data.put("ms", System.currentTimeMillis() - start);
        return data;
    }

    private Map<String, Object> checkDatabase() {
        long start = System.currentTimeMillis();
        Map<String, Object> item = item("database", "数据库连接");
        try {
            Integer one = jdbcTemplate.queryForObject("select 1", Integer.class);
            item.put("ok", one != null && one == 1);
            item.put("detail", "MySQL 连接正常 · 库 " + dbName(datasourceUrl));
        } catch (Exception e) {
            item.put("ok", false);
            item.put("detail", "连接失败：" + trim(e.getMessage()));
        }
        item.put("ms", System.currentTimeMillis() - start);
        return item;
    }

    private Map<String, Object> checkTables() {
        long start = System.currentTimeMillis();
        Map<String, Object> item = item("tables", "数据表可读");
        try {
            // 自检必须实时查，不复用 tableCounts() 的 30 秒缓存，否则缓存命中时这一项等于没检查
            Map<String, Object> counts = new LinkedHashMap<>();
            for (String table : TABLES) {
                counts.put(table, jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class));
            }
            item.put("ok", true);
            item.put("detail", counts.size() + " 张表全部可读，共 " + totalRows(counts) + " 行数据");
            item.put("counts", counts);
        } catch (Exception e) {
            item.put("ok", false);
            item.put("detail", "读取失败：" + trim(e.getMessage()));
        }
        item.put("ms", System.currentTimeMillis() - start);
        return item;
    }

    private Map<String, Object> checkPromptLab() {
        long start = System.currentTimeMillis();
        Map<String, Object> item = item("prompt-lab", "Prompt 评测台（表与种子数据）");
        try {
            Integer versions = jdbcTemplate.queryForObject("select count(*) from jb_prompt_version", Integer.class);
            Integer cases = jdbcTemplate.queryForObject("select count(*) from jb_prompt_eval_case", Integer.class);
            Integer logs = jdbcTemplate.queryForObject("select count(*) from jb_llm_call_log", Integer.class);
            int v = versions == null ? 0 : versions;
            int c = cases == null ? 0 : cases;
            int l = logs == null ? 0 : logs;
            item.put("ok", v > 0 && c > 0);
            item.put("detail", v + " 个 Prompt 版本 · " + c + " 个评测用例 · " + l + " 条调用审计"
                    + (v > 0 && c > 0 ? "" : "（请先执行 sql/03-prompt-lab-seed.sql）"));
        } catch (Exception e) {
            item.put("ok", false);
            item.put("detail", "读取失败：" + trim(e.getMessage()));
        }
        item.put("ms", System.currentTimeMillis() - start);
        return item;
    }

    /**
     * 扣子项：配置齐全 + 真实鉴权探针（GET /v1/workspaces）。
     * 以前只判 token/id 非空，PAT 被重置时这里照样是绿灯，自检形同虚设。
     */
    private Map<String, Object> checkCoze(TokenProbe probe) {
        Map<String, Object> item = item("coze", "扣子工作流配置与鉴权");
        List<String> missing = new ArrayList<>();
        if (isBlank(cozeProperties.getToken())) {
            missing.add("token");
        }
        if (isBlank(cozeProperties.getWorkFlowResumeId())) {
            missing.add("W1 简历解析");
        }
        if (isBlank(cozeProperties.getWorkFlowMatchId())) {
            missing.add("W2 岗位匹配");
        }
        if (isBlank(cozeProperties.getWorkFlowInterviewId())) {
            missing.add("W3 模拟面试");
        }
        if (isBlank(cozeProperties.getWorkFlowReportId())) {
            missing.add("W4 求职周报");
        }
        if (isBlank(cozeProperties.getWorkFlowCareerId())) {
            missing.add("W5 岗位推荐");
        }
        if (!missing.isEmpty()) {
            item.put("ok", false);
            item.put("detail", "缺少配置：" + String.join("、", missing));
            return item;
        }
        item.put("ok", probe.ok());
        item.put("detail", probe.ok()
                ? "PAT 鉴权通过 · 可访问 " + probe.spaces() + " 个工作空间 · 5 个工作流 id 已配置"
                : "5 个工作流 id 已配置，但 PAT 鉴权失败：" + probe.detail() + "｜" + probe.hint());
        item.put("ms", probe.ms());
        return item;
    }

    private Map<String, Object> checkQiniu() {
        long start = System.currentTimeMillis();
        Map<String, Object> item = item("qiniu", "七牛云存储（可选留存）");
        item.put("optional", true);
        List<String> missing = new ArrayList<>();
        if (isBlank(qiniuAccessKey)) {
            missing.add("access-key");
        }
        if (isBlank(qiniuBucket)) {
            missing.add("bucket");
        }
        if (isBlank(qiniuDomain)) {
            missing.add("domain");
        }
        if (!missing.isEmpty()) {
            item.put("ok", false);
            item.put("detail", "未启用：" + String.join("、", missing) + " 为空；简历解析已改走扣子 file_id，不影响使用");
            item.put("ms", System.currentTimeMillis() - start);
            return item;
        }
        // 配置齐了不等于域名活着：七牛测试域名被回收后仍会「配置正确」，所以要真发一次 HEAD
        String error = probeQiniuDomain();
        item.put("ok", error == null);
        item.put("detail", error == null
                ? "bucket " + qiniuBucket + " · 域名可达（" + qiniuDomain + "）"
                : "bucket " + qiniuBucket + " · 域名不可达（" + error + "）；解析已改走扣子 file_id，"
                + "此项不影响使用，如需保留归档请换自定义域名");
        item.put("ms", System.currentTimeMillis() - start);
        return item;
    }

    private Map<String, Object> checkBot(TokenProbe probe) {
        Map<String, Object> item = item("bot", "站内 AI 助手");
        if (isBlank(cozeProperties.getBotId())) {
            item.put("ok", false);
            item.put("detail", "未配置 bot-id，悬浮助手会隐藏");
            return item;
        }
        String bot = "bot " + cozeProperties.getBotId() + " · user " + cozeProperties.getUserId();
        if (!probe.ok()) {
            item.put("ok", false);
            item.put("detail", bot + " · PAT 鉴权失败：" + probe.detail());
            item.put("ms", probe.ms());
            return item;
        }
        item.put("ok", true);
        item.put("detail", bot + " · " + lastAssistantCall());
        item.put("ms", probe.ms());
        return item;
    }

    /** PAT 探针：调一次 GET /v1/workspaces，能通即令牌有效（顺带拿到可访问空间数） */
    private TokenProbe probeCozeToken() {
        if (isBlank(cozeProperties.getToken())) {
            return new TokenProbe(false, 0, "未配置 coze.api.token", "在 application.yml 填 PAT 或设环境变量 COZE_TOKEN", 0);
        }
        long start = System.currentTimeMillis();
        try {
            JSONObject resp = cozeApiClient.get("/v1/workspaces?page_num=1&page_size=20", Duration.ofSeconds(8));
            JSONObject data = resp.getJSONObject("data");
            int count = data == null || data.getJSONArray("items") == null ? 0 : data.getJSONArray("items").size();
            return new TokenProbe(true, count, "PAT 有效", "", System.currentTimeMillis() - start);
        } catch (CozeApiException e) {
            return new TokenProbe(false, 0, "code=" + e.getCode() + " " + trim(e.getMsg()), e.getHint(),
                    System.currentTimeMillis() - start);
        } catch (RuntimeException e) {
            return new TokenProbe(false, 0, "接口不可达：" + trim(e.getMessage()), "检查网络或 coze.api.base-url",
                    System.currentTimeMillis() - start);
        }
    }

    /** 对七牛域名发一次 HEAD：返回 null 表示可达，否则返回失败原因 */
    private String probeQiniuDomain() {
        String url = qiniuDomain.trim();
        if (!url.startsWith("http")) {
            url = "http://" + url;
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);
            int code = conn.getResponseCode();
            return code >= 200 && code < 400 ? null : "HTTP " + code;
        } catch (Exception e) {
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            return trim(msg);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    /** 读最近一次助手调用记录，证明不只是「配了 bot-id」，而是真的调通过 */
    private String lastAssistantCall() {
        try {
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                    "select status, create_time, cost_ms from jb_llm_call_log where scene like 'assistant%' "
                            + "order by id desc limit 1");
            if (rows == null || rows.isEmpty()) {
                return "暂无助手调用记录（在本页悬浮助手里问一句即可验证）";
            }
            Map<String, Object> row = rows.get(0);
            Object time = row.get("create_time");
            return "最近一次对话 " + (time == null ? "-" : String.valueOf(time).substring(0, Math.min(19, String.valueOf(time).length())))
                    + " " + row.get("status") + "（" + row.get("cost_ms") + "ms）";
        } catch (Exception e) {
            return "历史调用记录读取失败：" + trim(e.getMessage());
        }
    }

    /** 12 张表的行数统计，30 秒 TTL 缓存，避免设置页每次刷新都打 12 条 count(*) */
    private Map<String, Object> tableCounts() {
        return cacheService.get("system:tableCounts", 30_000L, () -> {
            Map<String, Object> counts = new LinkedHashMap<>();
            for (String table : TABLES) {
                counts.put(table, jdbcTemplate.queryForObject("select count(*) from " + table, Integer.class));
            }
            return counts;
        });
    }

    private int totalRows(Map<String, Object> counts) {
        int total = 0;
        for (Object value : counts.values()) {
            total += value == null ? 0 : ((Number) value).intValue();
        }
        return total;
    }

    private Map<String, Object> item(String key, String name) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("key", key);
        item.put("name", name);
        item.put("ok", false);
        item.put("detail", "");
        item.put("optional", false);
        item.put("ms", 0);
        return item;
    }

    private Map<String, Object> cozeInfo() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("baseUrl", cozeProperties.getBaseUrl());
        map.put("tokenConfigured", !isBlank(cozeProperties.getToken()));
        map.put("appId", isBlank(cozeProperties.getAppId()) ? "" : cozeProperties.getAppId());
        map.put("workflowVersion", isBlank(cozeProperties.getWorkflowVersion()) ? "" : cozeProperties.getWorkflowVersion());
        map.put("connectorId", isBlank(cozeProperties.getConnectorId()) ? "1024(默认)" : cozeProperties.getConnectorId());
        map.put("asyncMode", cozeProperties.isAsyncMode());
        map.put("botConfigured", !isBlank(cozeProperties.getBotId()));
        map.put("workflows", List.of(
                workflow("W1", "简历解析", cozeProperties.getWorkFlowResumeId()),
                workflow("W2", "岗位匹配", cozeProperties.getWorkFlowMatchId()),
                workflow("W3", "模拟面试", cozeProperties.getWorkFlowInterviewId()),
                workflow("W4", "求职周报", cozeProperties.getWorkFlowReportId()),
                workflow("W5", "岗位推荐", cozeProperties.getWorkFlowCareerId())
        ));
        return map;
    }

    private Map<String, Object> workflow(String code, String name, String id) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", code);
        map.put("name", name);
        map.put("id", isBlank(id) ? "" : id);
        return map;
    }

    private Map<String, Object> qiniuInfo() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("bucket", qiniuBucket);
        map.put("domain", qiniuDomain);
        map.put("configured", !isBlank(qiniuAccessKey) && !isBlank(qiniuBucket) && !isBlank(qiniuDomain));
        return map;
    }

    private String dbName(String url) {
        if (url == null) {
            return "";
        }
        // 先砍掉查询串，否则 serverTimezone=Asia/Shanghai 里的斜杠会被误当成分隔符
        String base = url;
        int question = base.indexOf('?');
        if (question >= 0) {
            base = base.substring(0, question);
        }
        int slash = base.lastIndexOf('/');
        return slash < 0 ? base : base.substring(slash + 1);
    }

    /** 只暴露 host:端口/库名，账号密码与一堆参数不往页面带 */
    private String hostAndDb(String url) {
        if (url == null) {
            return "";
        }
        String hostPart = "";
        int scheme = url.indexOf("//");
        if (scheme >= 0) {
            int slash = url.indexOf('/', scheme + 2);
            if (slash > 0) {
                hostPart = url.substring(scheme + 2, slash);
            }
        }
        return hostPart + "/" + dbName(url);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String trim(String msg) {
        if (msg == null) {
            return "未知错误";
        }
        return msg.length() > 120 ? msg.substring(0, 120) + "..." : msg;
    }
}
