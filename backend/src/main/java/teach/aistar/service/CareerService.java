package teach.aistar.service;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.auth.AuthContext;
import teach.aistar.auth.AuthException;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.CareerPlanMapper;
import teach.aistar.mapper.JobMarketMapper;
import teach.aistar.model.CareerPlan;
import teach.aistar.model.JobMarket;
import teach.aistar.model.Resume;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.WorkflowJsonUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面5「AI 岗位推荐」的业务链路：
 * 简历文本 → 扣子 W5（入参 resume_text）→ 推荐岗位 / 就业预测 / 薪资预测 → 落库
 * <p>
 * W5 结束节点约定返回一个 JSON 对象：
 * {
 *   "recommend_jobs": [{"job":"…","match_reason":"…","gap":"…","salary":"…"}],
 *   "outlook": {"trend":"…","demand":"…","competition":"…","advice":"…"},
 *   "salary": {"range":"…","city":"…","basis":"…"}
 * }
 */
@Service
public class CareerService {

    private static final Logger log = LoggerFactory.getLogger(CareerService.class);

    private final CozeWorkflowService workflowService;
    private final CozeProperties properties;
    private final ResumeService resumeService;
    private final CareerPlanMapper careerPlanMapper;
    private final JobMarketMapper jobMarketMapper;

    public CareerService(CozeWorkflowService workflowService, CozeProperties properties,
                         ResumeService resumeService, CareerPlanMapper careerPlanMapper,
                         JobMarketMapper jobMarketMapper) {
        this.workflowService = workflowService;
        this.properties = properties;
        this.resumeService = resumeService;
        this.careerPlanMapper = careerPlanMapper;
        this.jobMarketMapper = jobMarketMapper;
    }

    /** 工作流返回的 job_links 是否为空（null / 空数组 / 数组里没有 url 都算空） */
    private boolean isEmptyLinks(Object links) {
        if (links == null) {
            return true;
        }
        JSONArray arr = WorkflowJsonUtils.asArray(links, "job_links");
        if (arr == null || arr.isEmpty()) {
            return true;
        }
        for (Object item : arr) {
            JSONObject jo = WorkflowJsonUtils.asObject(item);
            if (jo != null && jo.get("url") instanceof String u && !u.isBlank()) {
                return false;
            }
        }
        return true;
    }

    /** 兼容两种接法：① 结束节点直接输出 recommend_jobs；② 结束节点只输出一个 JSON 字符串 */
    private JSONObject normalizeResult(WorkflowRunResult result) {
        JSONObject obj = WorkflowJsonUtils.asObject(result.getData());
        if (obj == null) {
            throw new IllegalStateException("岗位推荐工作流返回格式异常，无法解析");
        }
        if (obj.get("recommend_jobs") == null) {
            for (String key : new String[]{"result", "output", "data", "text", "content"}) {
                Object inner = obj.get(key);
                if (inner instanceof String text) {
                    JSONObject parsed = WorkflowJsonUtils.asObject(text);
                    if (parsed != null && parsed.get("recommend_jobs") != null) {
                        return parsed;
                    }
                }
            }
        }
        return obj;
    }

    /** 取岗位链接，兼容几种可能的字段名 */
    private Object pickLinks(JSONObject obj) {
        Object links = obj.get("job_links");
        if (links == null) {
            for (String key : new String[]{"jobLinks", "links", "job_list", "jobs_with_url"}) {
                if (obj.get(key) != null) {
                    return obj.get(key);
                }
            }
        }
        return links;
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** 是否已配置 W5 工作流 id */
    public boolean configured() {
        String id = properties.getWorkFlowCareerId();
        return id != null && !id.isBlank() && !id.startsWith("TODO");
    }

    public Map<String, Object> run(Integer resumeId) {
        if (!configured()) {
            throw new IllegalStateException("岗位推荐工作流 ID 未配置，请在 application.yml 填 coze.api.work-flow-career-id");
        }
        Resume resume = resumeService.getById(resumeId);

        String resumeText = resume.toPlainText();
        WorkflowRunResult result = null;
        JSONObject obj = null;
        Object links = null;
        // 搜索插件会偶发限流/空结果：链接为空就重试一次，仍然为空才按空态落库
        for (int attempt = 0; attempt < 2; attempt++) {
            result = workflowService.run(
                    properties.getWorkFlowCareerId(),
                    Map.of("resume_text", resumeText)
            );
            if (!result.isSuccess()) {
                throw new IllegalStateException("岗位推荐工作流执行失败：" + result.getMsg());
            }
            obj = normalizeResult(result);
            links = pickLinks(obj);
            if (!isEmptyLinks(links) || attempt == 1) {
                break;
            }
            log.warn("工作流本次未返回可用岗位链接，3 秒后重试一次 resumeId={}", resumeId);
            sleepQuietly(3000);
        }

        CareerPlan plan = new CareerPlan();
        plan.setResumeId(resume.getId());
        plan.setResumeName(resume.getXingming());
        plan.setJobsJson(WorkflowJsonUtils.toJsonString(obj.get("recommend_jobs")));
        plan.setOutlookJson(WorkflowJsonUtils.toJsonString(obj.get("outlook")));
        plan.setSalaryJson(WorkflowJsonUtils.toJsonString(obj.get("salary")));
        // 联网搜索得到的近期就业形势（工作流没接搜索节点时为空）
        Object market = obj.get("market");
        if (market == null) {
            for (String key : new String[]{"market_now", "realtime", "search_result"}) {
                if (obj.get(key) != null) {
                    market = obj.get(key);
                    break;
                }
            }
        }
        plan.setMarketJson(market == null ? null : WorkflowJsonUtils.toJsonString(market));
        // 只保留工作流搜索节点实时返回的真实岗位链接；没有就存空，前端显示空态，不做任何本地拼接
        plan.setLinksJson(isEmptyLinks(links) ? null : WorkflowJsonUtils.toJsonString(links));
        plan.setRawJson(result.getRawData() != null ? result.getRawData() : WorkflowJsonUtils.toJsonString(obj));
        careerPlanMapper.save(plan);

        log.info("岗位推荐完成 resumeId={} id={}", resumeId, plan.getId());

        Map<String, Object> data = new HashMap<>();
        data.put("success", true);
        data.put("plan", plan);
        data.put("raw", result.getData());
        data.put("cost", result.getCost());
        return data;
    }

    /** 近期岗位薪资行情：按登录账号隔离存 jb_job_market，首次访问播种默认行情；支持增删改 */
    public Map<String, Object> market() {
        Integer ownerId = AuthContext.ownerId();
        if (jobMarketMapper.countByOwner(ownerId) == 0) {
            seedDefaultMarket(ownerId);
            log.info("已为账号 {} 播种默认岗位行情 29 条", ownerId);
        }
        List<Map<String, Object>> rows = new ArrayList<>();
        for (JobMarket r : jobMarketMapper.findAllByOwner(ownerId)) {
            Map<String, Object> item = new HashMap<>();
            item.put("id", r.getId());
            item.put("job", r.getJob());
            item.put("city", r.getCity());
            item.put("salary", r.getSalary());
            item.put("trend", r.getStatus());
            item.put("url", r.getUrl());
            item.put("updated", r.getUpdateTime() == null ? null : r.getUpdateTime().toString());
            rows.add(item);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("updated", marketUpdatedText(rows));
        data.put("note", "行情表支持增删改：点「添加行情」收录你在搜索引擎看到的岗位，填了网址的行会出现跳转按钮；"
                + "城市与岗位筛选选项随你的数据自动更新。默认行情抓取自 BOSS 直聘公开岗位页（2026-11-19）。");
        data.put("list", rows);
        return data;
    }

    /** 行情更新时间：取最近一次编辑时间，没有编辑过就展示默认抓取日期 */
    private String marketUpdatedText(List<Map<String, Object>> rows) {
        String latest = rows.stream()
                .map(r -> (String) r.get("updated"))
                .filter(u -> u != null && !u.isBlank())
                .max(String::compareTo)
                .orElse(null);
        if (latest != null) {
            return latest.length() > 10 ? latest.substring(0, 10).replace("T", " ") : latest;
        }
        return "2026年11月19日";
    }

    /** 首次访问播种：把原内置的 29 条默认行情写入该账号名下 */
    private void seedDefaultMarket(Integer ownerId) {
        for (JobMarket r : defaultMarketRows()) {
            r.setOwnerId(ownerId);
            jobMarketMapper.insert(r);
        }
    }

    private List<JobMarket> defaultMarketRows() {
        List<JobMarket> rows = new ArrayList<>();
        // 郑州：前端
        rows.add(mk("前端开发工程师（Vue，盛大印刷）", "郑州", "7-12K", "在招"));
        rows.add(mk("前端开发工程师（中科软）", "郑州", "6-10K·13薪", "在招"));
        rows.add(mk("前端开发工程师（辉煌科技）", "郑州", "8-12K·13薪", "在招"));
        rows.add(mk("前端开发工程师（AI 应用方向，蓝博电子）", "郑州", "10-15K", "在招"));
        rows.add(mk("前端开发工程师（供应链系统，蜜雪冰城）", "郑州", "15-24K", "在招"));
        rows.add(mk("前端开发工程师（中科曙光）", "郑州", "15-25K", "在招"));
        // 郑州：后端
        rows.add(mk("Java 软件开发工程师（1-3 年，猫漫剧）", "郑州", "5-10K", "在招"));
        rows.add(mk("JAVA 软件开发工程师（合讯科技）", "郑州", "5-7K·13薪", "在招"));
        rows.add(mk("Java 软件开发工程师（应届可投，朋采）", "郑州", "6-8K", "在招"));
        rows.add(mk("软件开发工程师（前后端，云立方）", "郑州", "7-10K", "在招"));
        rows.add(mk("高级 Java 后端开发工程师（第三维度）", "郑州", "9-14K", "在招"));
        rows.add(mk("高级 Java 开发工程师（信源信息）", "郑州", "10-15K", "在招"));
        rows.add(mk("系统开发工程师（资深 Java，蜜雪冰城）", "郑州", "面议", "在招"));
        rows.add(mk("JAVA 开发（全栈要求，风速科技）", "郑州", "面议", "在招"));
        rows.add(mk("后端开发（信贷微服务，软盟技术）", "郑州", "面议", "在招"));
        rows.add(mk("中级 Java 开发工程师（小金豆）", "郑州", "面议", "在招"));
        // 杭州
        rows.add(mk("Java 开发工程师（中电金信）", "杭州", "10-15K", "在招"));
        rows.add(mk("JAVA 技术工程师（工业物联网，逾进科技）", "杭州", "9-12K", "在招"));
        rows.add(mk("Java 开发工程师（亿保集团）", "杭州", "15-18K·14薪", "在招"));
        rows.add(mk("Java 开发工程师（中汇通航）", "杭州", "15-25K", "在招"));
        rows.add(mk("Java 开发工程师（外企德科数字）", "杭州", "15-30K·14薪", "在招"));
        rows.add(mk("Java 开发工程师（九思金信）", "杭州", "15-30K", "在招"));
        rows.add(mk("高级 Java（杭州农信，艾融软件）", "杭州", "17-19K", "在招"));
        // 上海
        rows.add(mk("Java（初/中/高级，新致软件）", "上海", "12-20K", "在招"));
        rows.add(mk("Java 开发工程师（鼎格工业软件）", "上海", "15-20K·14薪", "在招"));
        rows.add(mk("后台开发（云主机，UCloud）", "上海", "15-25K", "在招"));
        rows.add(mk("Java 后台开发工程师（巨鲨医疗）", "上海", "25-35K·14薪", "在招"));
        // 北京：大模型方向
        rows.add(mk("大模型应用工程师（卡特加特）", "北京", "面议", "在招"));
        rows.add(mk("大模型应用开发工程师（非凸科技）", "北京", "面议", "在招"));
        return rows;
    }

    private JobMarket mk(String job, String city, String salary, String status) {
        JobMarket r = new JobMarket();
        r.setJob(job);
        r.setCity(city);
        r.setSalary(salary);
        r.setStatus(status);
        return r;
    }

    /** 新增一条行情（岗位/城市必填；网址只允许 http/https，防 XSS 跳转） */
    public JobMarket addMarketRow(Map<String, String> body) {
        JobMarket row = fromMarketBody(body);
        jobMarketMapper.save(row);
        return jobMarketMapper.findByIdAndOwner(row.getId(), AuthContext.ownerId());
    }

    /** 编辑一条行情（校验归属权） */
    public JobMarket updateMarketRow(Integer id, Map<String, String> body) {
        JobMarket existing = jobMarketMapper.findByIdAndOwner(id, AuthContext.ownerId());
        if (existing == null) {
            throw new AuthException(404, "行情记录不存在或无权修改");
        }
        JobMarket row = fromMarketBody(body);
        row.setId(id);
        jobMarketMapper.update(row);
        return jobMarketMapper.findByIdAndOwner(id, AuthContext.ownerId());
    }

    /** 删除一条行情（校验归属权） */
    public void deleteMarketRow(Integer id) {
        if (jobMarketMapper.deleteByIdAndOwner(id, AuthContext.ownerId()) == 0) {
            throw new AuthException(404, "行情记录不存在或无权删除");
        }
    }

    /** 从请求体提取行情字段并做基础校验 */
    private JobMarket fromMarketBody(Map<String, String> body) {
        String job = trimToNull(body == null ? null : body.get("job"));
        String city = trimToNull(body == null ? null : body.get("city"));
        if (job == null || job.length() > 128) {
            throw new AuthException(400, "岗位名称必填且不超过 128 字");
        }
        if (city == null || city.length() > 32) {
            throw new AuthException(400, "城市必填且不超过 32 字");
        }
        String salary = trimToNull(body.get("salary"));
        String status = trimToNull(body.get("status"));
        String url = trimToNull(body.get("url"));
        if (url != null && !(url.startsWith("http://") || url.startsWith("https://"))) {
            throw new AuthException(400, "网址必须以 http:// 或 https:// 开头");
        }
        if (url != null && url.length() > 512) {
            throw new AuthException(400, "网址过长");
        }
        JobMarket row = new JobMarket();
        row.setJob(job);
        row.setCity(city);
        row.setSalary(salary == null ? "面议" : salary);
        row.setStatus(status == null ? "在招" : status);
        row.setUrl(url);
        return row;
    }

    private String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    public List<CareerPlan> list() {
        return careerPlanMapper.findAll();
    }

    public CareerPlan getById(Integer id) {
        CareerPlan plan = careerPlanMapper.findById(id);
        if (plan == null) {
            throw new IllegalArgumentException("推荐记录不存在：" + id);
        }
        return plan;
    }

    /** 删除一条推荐记录 */
    public void delete(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("请指定要删除的推荐记录 id");
        }
        if (careerPlanMapper.findById(id) == null) {
            throw new IllegalArgumentException("推荐记录不存在：" + id);
        }
        careerPlanMapper.deleteById(id);
        log.info("删除岗位推荐记录 id={}", id);
    }
}
