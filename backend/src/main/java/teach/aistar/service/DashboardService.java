package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.InterviewMapper;
import teach.aistar.mapper.JobMatchMapper;
import teach.aistar.mapper.ResumeMapper;
import teach.aistar.mapper.WeeklyReportMapper;
import teach.aistar.model.Interview;
import teach.aistar.model.JobMatch;
import teach.aistar.model.WeeklyReport;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.WorkflowJsonUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面4「AI 求职看板」的业务链路：
 * 统计聚合（后端算）+ 扣子 W4 生成周报（入参 stats_json / period）
 */
@Service
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);

    private static final int RECENT_LIMIT = 5;

    private final ResumeMapper resumeMapper;
    private final JobMatchMapper jobMatchMapper;
    private final InterviewMapper interviewMapper;
    private final WeeklyReportMapper weeklyReportMapper;
    private final CozeWorkflowService workflowService;
    private final CozeProperties properties;

    public DashboardService(ResumeMapper resumeMapper, JobMatchMapper jobMatchMapper,
                            InterviewMapper interviewMapper, WeeklyReportMapper weeklyReportMapper,
                            CozeWorkflowService workflowService, CozeProperties properties) {
        this.resumeMapper = resumeMapper;
        this.jobMatchMapper = jobMatchMapper;
        this.interviewMapper = interviewMapper;
        this.weeklyReportMapper = weeklyReportMapper;
        this.workflowService = workflowService;
        this.properties = properties;
    }

    /** 看板统计：四个卡片 + 环比 + 近 7 天活动 + 最近记录 */
    public Map<String, Object> stats() {
        Map<String, Object> data = new HashMap<>();
        data.put("resumeCount", safe(resumeMapper.count()));
        data.put("matchCount", safe(jobMatchMapper.count()));
        data.put("avgMatchScore", safe(jobMatchMapper.avgScore()));
        data.put("interviewCount", safe(interviewMapper.count()));
        data.put("avgInterviewScore", safe(interviewMapper.avgScore()));

        List<JobMatch> matches = jobMatchMapper.findAll();
        List<Interview> interviews = interviewMapper.findAll();
        List<WeeklyReport> reports = weeklyReportMapper.findAll();
        data.put("reportCount", reports.size());

        // 本周 / 上周新增数量（用创建时间比较，用于卡片环比箭头）
        LocalDate monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        data.put("weekMatchCount", countInRange(matches, monday, monday.plusDays(7)));
        data.put("lastWeekMatchCount", countInRange(matches, monday.minusDays(7), monday));
        data.put("weekInterviewCount", countInRange(interviews, monday, monday.plusDays(7)));
        data.put("lastWeekInterviewCount", countInRange(interviews, monday.minusDays(7), monday));

        // 近 7 天每日活动量（匹配 / 面试）
        List<Map<String, Object>> daily = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            Map<String, Object> item = new HashMap<>();
            item.put("date", day.getMonthValue() + "-" + day.getDayOfMonth());
            item.put("match", countInRange(matches, day, day.plusDays(1)));
            item.put("interview", countInRange(interviews, day, day.plusDays(1)));
            daily.add(item);
        }
        data.put("daily", daily);

        data.put("recentMatches", matches.size() > RECENT_LIMIT ? matches.subList(0, RECENT_LIMIT) : matches);
        data.put("recentInterviews",
                interviews.size() > RECENT_LIMIT ? interviews.subList(0, RECENT_LIMIT) : interviews);
        data.put("latestReport", weeklyReportMapper.findLatest());
        return data;
    }

    /** 统计创建时间落在 [from, to) 区间的记录条数 */
    private int countInRange(List<?> list, LocalDate from, LocalDate to) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.atStartOfDay();
        int count = 0;
        for (Object item : list) {
            LocalDateTime time = null;
            if (item instanceof JobMatch m) {
                time = m.getCreateTime();
            } else if (item instanceof Interview i) {
                time = i.getCreateTime();
            }
            if (time != null && !time.isBefore(start) && time.isBefore(end)) {
                count++;
            }
        }
        return count;
    }

    /** 生成 AI 周报 */
    public Map<String, Object> generateReport(String period) {
        String realPeriod = (period == null || period.isBlank()) ? defaultPeriod() : period.trim();

        Map<String, Object> core = new HashMap<>();
        core.put("resumeCount", safe(resumeMapper.count()));
        core.put("matchCount", safe(jobMatchMapper.count()));
        core.put("avgMatchScore", safe(jobMatchMapper.avgScore()));
        core.put("interviewCount", safe(interviewMapper.count()));
        core.put("avgInterviewScore", safe(interviewMapper.avgScore()));

        String statsJson = JSON.toJSONString(core);

        WorkflowRunResult result = workflowService.run(
                properties.getWorkFlowReportId(),
                Map.of("stats_json", statsJson, "period", realPeriod)
        );
        if (!result.isSuccess()) {
            throw new IllegalStateException("求职周报工作流执行失败：" + result.getMsg());
        }

        JSONObject obj = WorkflowJsonUtils.asObject(result.getData());
        if (obj == null) {
            throw new IllegalStateException("求职周报工作流返回格式异常，无法解析");
        }

        WeeklyReport report = new WeeklyReport();
        report.setPeriod(realPeriod);
        report.setSummary(WorkflowJsonUtils.getString(obj, "summary", ""));
        report.setHighlights(WorkflowJsonUtils.toJsonString(obj.get("highlights")));
        report.setTodos(WorkflowJsonUtils.toJsonString(obj.get("todos")));
        report.setRisk(WorkflowJsonUtils.getString(obj, "risk", ""));
        report.setStatsJson(statsJson);
        weeklyReportMapper.save(report);

        log.info("周报生成完成 period={} id={}", realPeriod, report.getId());

        Map<String, Object> data = new HashMap<>();
        data.put("success", true);
        data.put("report", report);
        data.put("raw", result.getData());
        data.put("debugUrl", result.getDebugUrl());
        data.put("cost", result.getCost());
        return data;
    }

    public WeeklyReport latestReport() {
        return weeklyReportMapper.findLatest();
    }

    /** 删除一份周报 */
    public void deleteReport(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("请指定要删除的周报 id");
        }
        if (weeklyReportMapper.deleteById(id) == 0) {
            throw new IllegalArgumentException("周报不存在：" + id);
        }
        log.info("删除周报 id={}", id);
    }

    /** 默认周期：本周一 ~ 今天（用 TemporalAdjusters 避免月初算出 0 或负数日期） */
    private String defaultPeriod() {
        LocalDate today = LocalDate.now();
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return monday + " ~ " + today;
    }

    private Integer safe(Integer value) {
        return value == null ? 0 : value;
    }
}
