package teach.aistar.service;

import org.springframework.stereotype.Service;
import teach.aistar.mapper.ApplicationMapper;
import teach.aistar.mapper.CareerPlanMapper;
import teach.aistar.mapper.InterviewMapper;
import teach.aistar.mapper.JdLibraryMapper;
import teach.aistar.mapper.JobMatchMapper;
import teach.aistar.mapper.ResumeMapper;
import teach.aistar.mapper.WeeklyReportMapper;
import teach.aistar.model.Application;
import teach.aistar.model.Interview;
import teach.aistar.model.JobMatch;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据分析页的数据聚合：分数分布、等级分布、面试得分序列、投递阶段漏斗、技能缺口完成率
 * 只做统计，不调用任何工作流
 */
@Service
public class AnalyticsService {

    /** 投递阶段中文名，与分析页漏斗保持一致 */
    private static final Map<String, String> STAGE_NAMES = new LinkedHashMap<>();

    static {
        STAGE_NAMES.put("to_apply", "待投递");
        STAGE_NAMES.put("applied", "已投递");
        STAGE_NAMES.put("first", "一面");
        STAGE_NAMES.put("second", "二面");
        STAGE_NAMES.put("offer", "Offer");
        STAGE_NAMES.put("rejected", "已挂");
    }

    private final ResumeMapper resumeMapper;
    private final JobMatchMapper jobMatchMapper;
    private final InterviewMapper interviewMapper;
    private final WeeklyReportMapper weeklyReportMapper;
    private final JdLibraryMapper jdLibraryMapper;
    private final ApplicationMapper applicationMapper;
    private final CareerPlanMapper careerPlanMapper;
    private final SkillGapService skillGapService;

    public AnalyticsService(ResumeMapper resumeMapper, JobMatchMapper jobMatchMapper,
                            InterviewMapper interviewMapper, WeeklyReportMapper weeklyReportMapper,
                            JdLibraryMapper jdLibraryMapper, ApplicationMapper applicationMapper,
                            CareerPlanMapper careerPlanMapper, SkillGapService skillGapService) {
        this.resumeMapper = resumeMapper;
        this.jobMatchMapper = jobMatchMapper;
        this.interviewMapper = interviewMapper;
        this.weeklyReportMapper = weeklyReportMapper;
        this.jdLibraryMapper = jdLibraryMapper;
        this.applicationMapper = applicationMapper;
        this.careerPlanMapper = careerPlanMapper;
        this.skillGapService = skillGapService;
    }

    /** 分析页需要的全部数据，一次请求取回 */
    public Map<String, Object> summary() {
        List<JobMatch> matches = jobMatchMapper.findAll();
        List<Interview> interviews = interviewMapper.findAll();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("overview", overview(matches, interviews));
        data.put("scoreBuckets", scoreBuckets(matches));
        data.put("levelBuckets", levelBuckets(matches));
        data.put("matchTrend", matchTrend(matches));
        data.put("interviewPoints", interviewPoints(interviews));
        data.put("stageFunnel", stageFunnel());
        data.put("skill", skillSummary());
        data.put("topGaps", topGaps());
        return data;
    }

    private Map<String, Object> overview(List<JobMatch> matches, List<Interview> interviews) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resumeCount", safe(resumeMapper.count()));
        map.put("matchCount", safe(jobMatchMapper.count()));
        map.put("avgMatchScore", safe(jobMatchMapper.avgScore()));
        map.put("bestMatchScore", matches.stream()
                .map(JobMatch::getScore).filter(v -> v != null).max(Integer::compare).orElse(0));
        map.put("interviewCount", safe(interviewMapper.count()));
        map.put("avgInterviewScore", safe(interviewMapper.avgScore()));
        map.put("reportCount", weeklyReportMapper.findAll().size());
        map.put("jdCount", safe(jdLibraryMapper.count()));
        map.put("applicationCount", safe(applicationMapper.count()));
        map.put("careerCount", safe(careerPlanMapper.count()));
        // 匹配分数达到 75 分（「较高」档）的占比，作为「可投递率」参考
        long high = matches.stream().filter(m -> m.getScore() != null && m.getScore() >= 75).count();
        map.put("highMatchRate", matches.isEmpty() ? 0 : (int) Math.round(high * 100.0 / matches.size()));
        return map;
    }

    /** 匹配分数分档：0-40 / 40-60 / 60-75 / 75-90 / 90-100 */
    private List<Map<String, Object>> scoreBuckets(List<JobMatch> matches) {
        int[] limits = {40, 60, 75, 90, 101};
        int[] counts = new int[limits.length];
        for (JobMatch match : matches) {
            Integer score = match.getScore();
            if (score == null) {
                continue;
            }
            for (int i = 0; i < limits.length; i++) {
                if (score < limits[i]) {
                    counts[i]++;
                    break;
                }
            }
        }
        List<String> labels = List.of("0-40 低", "40-60 偏低", "60-75 中等", "75-90 较高", "90-100 高");
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", labels.get(i));
            item.put("count", counts[i]);
            result.add(item);
        }
        return result;
    }

    /** 等级分布（工作流返回的 level 字段） */
    private List<Map<String, Object>> levelBuckets(List<JobMatch> matches) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (JobMatch match : matches) {
            String level = match.getLevel();
            String name = (level == null || level.isBlank()) ? "未评级" : level.trim();
            counts.merge(name, 1, Integer::sum);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        counts.forEach((name, count) -> {
            Map<String, Object> item = new HashMap<>();
            item.put("name", name);
            item.put("count", count);
            result.add(item);
        });
        return result;
    }

    /** 按天的平均匹配分走势（最多最近 30 个有数据的日子） */
    private List<Map<String, Object>> matchTrend(List<JobMatch> matches) {
        Map<String, int[]> daily = new LinkedHashMap<>();
        for (JobMatch match : matches) {
            LocalDateTime time = match.getCreateTime();
            if (time == null || match.getScore() == null) {
                continue;
            }
            String key = time.toLocalDate().toString();
            int[] pair = daily.computeIfAbsent(key, k -> new int[2]);
            pair[0] += match.getScore();
            pair[1] += 1;
        }
        List<String> keys = new ArrayList<>(daily.keySet());
        keys.sort(String::compareTo);
        if (keys.size() > 30) {
            keys = keys.subList(keys.size() - 30, keys.size());
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (String key : keys) {
            int[] pair = daily.get(key);
            Map<String, Object> item = new HashMap<>();
            item.put("date", key.substring(5));
            item.put("avg", pair[1] == 0 ? 0 : (int) Math.round((double) pair[0] / pair[1]));
            item.put("count", pair[1]);
            result.add(item);
        }
        return result;
    }

    /** 每场面试的得分，前端画折线 */
    private List<Map<String, Object>> interviewPoints(List<Interview> interviews) {
        List<Map<String, Object>> result = new ArrayList<>();
        List<Interview> sorted = new ArrayList<>(interviews);
        sorted.sort((a, b) -> {
            LocalDateTime ta = a.getCreateTime() == null ? LocalDateTime.MIN : a.getCreateTime();
            LocalDateTime tb = b.getCreateTime() == null ? LocalDateTime.MIN : b.getCreateTime();
            return ta.compareTo(tb);
        });
        for (Interview interview : sorted) {
            Map<String, Object> item = new HashMap<>();
            LocalDateTime time = interview.getCreateTime();
            item.put("date", time == null ? "" : time.toLocalDate().toString().substring(5));
            item.put("score", interview.getTotalScore() == null ? 0 : interview.getTotalScore());
            item.put("resumeName", interview.getResumeName() == null ? "未关联简历" : interview.getResumeName());
            result.add(item);
        }
        return result;
    }

    /** 投递阶段漏斗（按看板列顺序，含 0 值列） */
    private List<Map<String, Object>> stageFunnel() {
        List<Application> applications = applicationMapper.findAll();
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, String> entry : STAGE_NAMES.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("stage", entry.getKey());
            item.put("name", entry.getValue());
            int count = (int) applications.stream()
                    .filter(a -> entry.getKey().equals(a.getStage()))
                    .count();
            item.put("count", count);
            result.add(item);
        }
        return result;
    }

    private Map<String, Object> skillSummary() {
        Map<String, Object> aggregate = skillGapService.aggregate();
        Map<String, Object> map = new LinkedHashMap<>();
        int total = ((Number) aggregate.getOrDefault("total", 0)).intValue();
        int done = ((Number) aggregate.getOrDefault("doneCount", 0)).intValue();
        map.put("total", total);
        map.put("done", done);
        map.put("pending", total - done);
        map.put("rate", total == 0 ? 0 : (int) Math.round(done * 100.0 / total));
        return map;
    }

    /** 出现频次最高的缺口项（最多 6 条），用来提示最该补的技能 */
    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> topGaps() {
        Map<String, Object> aggregate = skillGapService.aggregate();
        Object items = aggregate.get("items");
        List<Map<String, Object>> result = new ArrayList<>();
        if (!(items instanceof List<?> list)) {
            return result;
        }
        list.stream().limit(6).forEach(raw -> {
            if (raw instanceof Map<?, ?> item) {
                Map<String, Object> row = new HashMap<>();
                row.put("name", item.get("name"));
                row.put("count", item.get("count"));
                row.put("done", item.get("done"));
                row.put("from", item.get("from"));
                result.add(row);
            }
        });
        return result;
    }

    private Integer safe(Integer value) {
        return value == null ? 0 : value;
    }

    /** 当前日期字符串，页面上做「数据截止」提示用 */
    public String today() {
        return LocalDate.now().toString();
    }
}
