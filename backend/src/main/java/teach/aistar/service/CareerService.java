package teach.aistar.service;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.CareerPlanMapper;
import teach.aistar.model.CareerPlan;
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

    public CareerService(CozeWorkflowService workflowService, CozeProperties properties,
                         ResumeService resumeService, CareerPlanMapper careerPlanMapper) {
        this.workflowService = workflowService;
        this.properties = properties;
        this.resumeService = resumeService;
        this.careerPlanMapper = careerPlanMapper;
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

    /** 近期岗位薪资行情（真实抓取数据，来源 BOSS 直聘公开岗位页，不依赖联网搜索工作流） */
    public Map<String, Object> market() {
        List<Map<String, Object>> rows = new ArrayList<>();
        // 郑州：前端
        rows.add(row("前端开发工程师（Vue，盛大印刷）", "郑州", "7-12K", "在招"));
        rows.add(row("前端开发工程师（中科软）", "郑州", "6-10K·13薪", "在招"));
        rows.add(row("前端开发工程师（辉煌科技）", "郑州", "8-12K·13薪", "在招"));
        rows.add(row("前端开发工程师（AI 应用方向，蓝博电子）", "郑州", "10-15K", "在招"));
        rows.add(row("前端开发工程师（供应链系统，蜜雪冰城）", "郑州", "15-24K", "在招"));
        rows.add(row("前端开发工程师（中科曙光）", "郑州", "15-25K", "在招"));
        // 郑州：后端
        rows.add(row("Java 软件开发工程师（1-3 年，猫漫剧）", "郑州", "5-10K", "在招"));
        rows.add(row("JAVA 软件开发工程师（合讯科技）", "郑州", "5-7K·13薪", "在招"));
        rows.add(row("Java 软件开发工程师（应届可投，朋采）", "郑州", "6-8K", "在招"));
        rows.add(row("软件开发工程师（前后端，云立方）", "郑州", "7-10K", "在招"));
        rows.add(row("高级 Java 后端开发工程师（第三维度）", "郑州", "9-14K", "在招"));
        rows.add(row("高级 Java 开发工程师（信源信息）", "郑州", "10-15K", "在招"));
        rows.add(row("系统开发工程师（资深 Java，蜜雪冰城）", "郑州", "面议", "在招"));
        rows.add(row("JAVA 开发（全栈要求，风速科技）", "郑州", "面议", "在招"));
        rows.add(row("后端开发（信贷微服务，软盟技术）", "郑州", "面议", "在招"));
        rows.add(row("中级 Java 开发工程师（小金豆）", "郑州", "面议", "在招"));
        // 杭州
        rows.add(row("Java 开发工程师（中电金信）", "杭州", "10-15K", "在招"));
        rows.add(row("JAVA 技术工程师（工业物联网，逾进科技）", "杭州", "9-12K", "在招"));
        rows.add(row("Java 开发工程师（亿保集团）", "杭州", "15-18K·14薪", "在招"));
        rows.add(row("Java 开发工程师（中汇通航）", "杭州", "15-25K", "在招"));
        rows.add(row("Java 开发工程师（外企德科数字）", "杭州", "15-30K·14薪", "在招"));
        rows.add(row("Java 开发工程师（九思金信）", "杭州", "15-30K", "在招"));
        rows.add(row("高级 Java（杭州农信，艾融软件）", "杭州", "17-19K", "在招"));
        // 上海
        rows.add(row("Java（初/中/高级，新致软件）", "上海", "12-20K", "在招"));
        rows.add(row("Java 开发工程师（鼎格工业软件）", "上海", "15-20K·14薪", "在招"));
        rows.add(row("后台开发（云主机，UCloud）", "上海", "15-25K", "在招"));
        rows.add(row("Java 后台开发工程师（巨鲨医疗）", "上海", "25-35K·14薪", "在招"));
        // 北京：大模型方向
        rows.add(row("大模型应用工程师（卡特加特）", "北京", "面议", "在招"));
        rows.add(row("大模型应用开发工程师（非凸科技）", "北京", "面议", "在招"));

        Map<String, Object> data = new HashMap<>();
        data.put("updated", "2026年11月19日");
        data.put("note", "数据抓取自 BOSS 直聘公开岗位页（2026-11-19），薪资为招聘方标注区间而非实际 offer；标注「面议」表示该岗位未公开展示薪资。");
        data.put("list", rows);
        return data;
    }

    private Map<String, Object> row(String job, String city, String salary, String trend) {
        Map<String, Object> item = new HashMap<>();
        item.put("job", job);
        item.put("city", city);
        item.put("salary", salary);
        item.put("trend", trend);
        return item;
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
