package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.InterviewMapper;
import teach.aistar.model.Interview;
import teach.aistar.model.Resume;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.WorkflowJsonUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面3「AI 模拟面试」的业务链路，一条工作流用 stage 分两段：
 * <p>
 * stage=generate → 出题（入参 resume_text / jd_text）
 * stage=score    → 单题评分（入参 resume_text / jd_text / question / answer）
 */
@Service
public class InterviewService {

    private static final Logger log = LoggerFactory.getLogger(InterviewService.class);

    /**
     * 出题时的「接地」约束：简历原文包在标识之间，并显式禁止引用原文没有的项目/技术。
     * 扣子侧的提示词约束不稳定时，这里再加一道保险，避免 AI 凭空编造"电商订单系统""用户管理系统"之类。
     */
    /**
     * 出题时的「接地」约束：简历原文包在标识之间，明确禁止编造。
     * 只保留最短的一句，说太多反而会让模型把注意力从简历内容移开。
     */
    private static final String GROUNDING_HINT = "\n\n【出题约束】上文的引用块是简历全文，"
            + "只能围绕其中出现过的项目和技能提问，禁止提及其中没有的业务或技术；"
            + "至少 3 道题要直接点名其中的项目或技术名称。";

    private final CozeWorkflowService workflowService;
    private final CozeProperties properties;
    private final ResumeService resumeService;
    private final InterviewMapper interviewMapper;

    public InterviewService(CozeWorkflowService workflowService, CozeProperties properties,
                            ResumeService resumeService, InterviewMapper interviewMapper) {
        this.workflowService = workflowService;
        this.properties = properties;
        this.resumeService = resumeService;
        this.interviewMapper = interviewMapper;
    }

    /** 第 1 段：根据简历 + JD 生成面试题 */
    public Map<String, Object> generate(Integer resumeId, String jdText) {
        Resume resume = resumeService.getById(resumeId);

        Map<String, Object> params = new HashMap<>();
        params.put("stage", "generate");
        params.put("resume_text", "【简历原文开始】\n" + resume.toPlainText() + "\n【简历原文结束】" + GROUNDING_HINT);
        params.put("jd_text", jdText == null ? "" : jdText);
        params.put("question", "");
        params.put("answer", "");

        JSONArray questions = null;
        WorkflowRunResult result = null;
        // 模型偶尔不按 JSON 输出，导致题目为空；这里最多试两次，避免一次抖动就直接 503
        for (int attempt = 1; attempt <= 2 && (questions == null || questions.isEmpty()); attempt++) {
            result = workflowService.run(properties.getWorkFlowInterviewId(), params);
            if (!result.isSuccess()) {
                if (attempt == 2) {
                    throw new IllegalStateException("模拟面试工作流执行失败：" + result.getMsg());
                }
                continue;
            }
            questions = WorkflowJsonUtils.asArray(result.getData(), "questions");
            if (questions == null) {
                // 有些工作流会把 questions 当成字符串返回，这里再兜一次
                JSONObject obj = WorkflowJsonUtils.asObject(result.getData());
                if (obj != null) {
                    questions = WorkflowJsonUtils.asArray(obj.getString("questions"), "questions");
                }
            }
            if (questions == null || questions.isEmpty()) {
                log.warn("第 {} 次出题没有拿到题目，返回原文={}", attempt, result.getData());
            }
        }
        if (questions == null || questions.isEmpty()) {
            throw new IllegalStateException("工作流没有返回面试题，请检查 W3 的 generate 分支");
        }

        Interview interview = new Interview();
        interview.setResumeId(resume.getId());
        interview.setResumeName(resume.getXingming());
        interview.setJdText(jdText == null ? "" : jdText);
        interview.setQuestions(questions.toJSONString());
        interview.setAnswers("[]");
        interview.setStatus("ongoing");
        interviewMapper.save(interview);

        log.info("生成面试题 {} 道，interviewId={}", questions.size(), interview.getId());

        Map<String, Object> data = new HashMap<>();
        data.put("success", true);
        data.put("interviewId", interview.getId());
        data.put("resumeName", resume.getXingming());
        data.put("questions", questions);
        data.put("raw", result.getData());
        data.put("debugUrl", result.getDebugUrl());
        return data;
    }

    /** 第 2 段：逐题评分并汇总 */
    public Map<String, Object> submit(Integer interviewId, List<Map<String, String>> answers) {
        if (answers == null || answers.isEmpty()) {
            throw new IllegalArgumentException("请至少回答一道题");
        }
        Interview interview = interviewMapper.findById(interviewId);
        if (interview == null) {
            throw new IllegalArgumentException("面试记录不存在：" + interviewId);
        }
        Resume resume = resumeService.getById(interview.getResumeId());
        String resumeText = resume.toPlainText();
        String jdText = interview.getJdText() == null ? "" : interview.getJdText();

        List<Map<String, Object>> details = new ArrayList<>();
        List<Object> rawList = new ArrayList<>();
        Map<String, List<Integer>> dimensionValues = new LinkedHashMap<>();
        int scoreSum = 0;
        int scoredCount = 0;

        for (Map<String, String> item : answers) {
            String question = item.getOrDefault("q", "");
            String answer = item.getOrDefault("answer", "");

            Map<String, Object> params = new HashMap<>();
            params.put("stage", "score");
            params.put("resume_text", resumeText);
            params.put("jd_text", jdText);
            params.put("question", question);
            params.put("answer", answer);

            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("q", question);
            detail.put("answer", answer);
            // 空答案不调用工作流：既省调用次数，也避免未作答的题把总分拉低；
            // 仍保留一条占位 detail，保证前端按题目下标渲染时不串行。
            if (answer == null || answer.isBlank()) {
                detail.put("score", null);
                detail.put("comment", "未作答，未计入评分");
                detail.put("error", "未作答");
                details.add(detail);
                continue;
            }
            try {
                WorkflowRunResult result = workflowService.run(properties.getWorkFlowInterviewId(), params);
                rawList.add(result.getData());
                JSONObject obj = WorkflowJsonUtils.asObject(result.getData());
                if (obj == null) {
                    detail.put("error", "评分返回格式异常");
                    details.add(detail);
                    continue;
                }
                Integer score = WorkflowJsonUtils.getInt(obj, "score");
                detail.put("score", score);
                detail.put("comment", WorkflowJsonUtils.getString(obj, "comment", ""));
                detail.put("suggestion", WorkflowJsonUtils.getString(obj, "suggestion", ""));
                detail.put("dimensions", obj.getJSONObject("dimensions"));

                if (score != null) {
                    scoreSum += score;
                    scoredCount++;
                }
                JSONObject dims = obj.getJSONObject("dimensions");
                if (dims != null) {
                    for (String key : dims.keySet()) {
                        Integer value = dims.getInteger(key);
                        if (value != null) {
                            dimensionValues.computeIfAbsent(key, k -> new ArrayList<>()).add(value);
                        }
                    }
                }
            } catch (RuntimeException e) {
                log.warn("单题评分失败：{}", e.getMessage());
                detail.put("error", e.getMessage());
            }
            details.add(detail);
        }

        Integer totalScore = scoredCount == 0 ? 0 : Math.round((float) scoreSum / scoredCount);
        Map<String, Integer> avgDimensions = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> entry : dimensionValues.entrySet()) {
            List<Integer> values = entry.getValue();
            int sum = values.stream().mapToInt(Integer::intValue).sum();
            avgDimensions.put(entry.getKey(), Math.round((float) sum / values.size()));
        }

        JSONObject feedback = new JSONObject();
        feedback.put("comment", "共评分 " + scoredCount + " 题，平均得分 " + totalScore + " 分。");
        feedback.put("dimensions", avgDimensions);
        List<String> suggestions = new ArrayList<>();
        for (Map<String, Object> detail : details) {
            Object suggestion = detail.get("suggestion");
            if (suggestion != null && !String.valueOf(suggestion).isBlank()) {
                suggestions.add(String.valueOf(suggestion));
            }
        }
        feedback.put("suggestion", suggestions.isEmpty() ? "" : String.join("；", suggestions));

        interview.setAnswers(JSON.toJSONString(details));
        interview.setTotalScore(totalScore);
        interview.setFeedback(feedback.toJSONString());
        interview.setStatus("finished");
        interviewMapper.updateResult(interview);

        log.info("面试评分完成 interviewId={} 总分={}", interviewId, totalScore);

        Map<String, Object> data = new HashMap<>();
        data.put("success", true);
        data.put("interviewId", interviewId);
        data.put("totalScore", totalScore);
        data.put("dimensions", avgDimensions);
        data.put("details", details);
        data.put("interview", interview);
        data.put("raw", rawList);
        return data;
    }

    public List<Interview> list() {
        return interviewMapper.findAll();
    }

    public Interview getById(Integer id) {
        Interview interview = interviewMapper.findById(id);
        if (interview == null) {
            throw new IllegalArgumentException("面试记录不存在：" + id);
        }
        return interview;
    }

    /** 删除一场面试记录 */
    public void delete(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("请指定要删除的面试记录 id");
        }
        if (interviewMapper.findById(id) == null) {
            throw new IllegalArgumentException("面试记录不存在：" + id);
        }
        interviewMapper.deleteById(id);
        log.info("删除面试记录 id={}", id);
    }
}
