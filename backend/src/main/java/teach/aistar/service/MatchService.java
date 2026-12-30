package teach.aistar.service;

import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.JobMatchMapper;
import teach.aistar.model.JobMatch;
import teach.aistar.model.Resume;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.WorkflowJsonUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 页面2「AI 岗位匹配」的业务链路：
 * 简历文本 + JD → 扣子 W2（入参 resume_text / jd_text）→ score/level/hit/gap/suggestion → 落库
 */
@Service
public class MatchService {

    private static final Logger log = LoggerFactory.getLogger(MatchService.class);

    private final CozeWorkflowService workflowService;
    private final CozeProperties properties;
    private final ResumeService resumeService;
    private final JobMatchMapper jobMatchMapper;

    public MatchService(CozeWorkflowService workflowService, CozeProperties properties,
                        ResumeService resumeService, JobMatchMapper jobMatchMapper) {
        this.workflowService = workflowService;
        this.properties = properties;
        this.resumeService = resumeService;
        this.jobMatchMapper = jobMatchMapper;
    }

    public Map<String, Object> run(Integer resumeId, String jdText) {
        if (jdText == null || jdText.isBlank()) {
            throw new IllegalArgumentException("请粘贴岗位 JD");
        }

        Resume resume = resumeService.getById(resumeId);

        WorkflowRunResult result = workflowService.run(
                properties.getWorkFlowMatchId(),
                Map.of(
                        "resume_text", resume.toPlainText(),
                        "jd_text", jdText
                )
        );
        if (!result.isSuccess()) {
            throw new IllegalStateException("岗位匹配工作流执行失败：" + result.getMsg());
        }

        JSONObject obj = WorkflowJsonUtils.asObject(result.getData());
        if (obj == null) {
            throw new IllegalStateException("岗位匹配工作流返回格式异常，无法解析");
        }

        JobMatch match = new JobMatch();
        match.setResumeId(resume.getId());
        match.setResumeName(resume.getXingming());
        match.setJdText(jdText);
        match.setScore(WorkflowJsonUtils.getInt(obj, "score"));
        match.setLevel(WorkflowJsonUtils.getString(obj, "level", "未知"));
        match.setHitPoints(WorkflowJsonUtils.toJsonString(obj.get("hit_points")));
        match.setGapPoints(WorkflowJsonUtils.toJsonString(obj.get("gap_points")));
        match.setSuggestion(WorkflowJsonUtils.getString(obj, "suggestion", ""));
        match.setRawJson(result.getRawData());
        jobMatchMapper.save(match);

        log.info("岗位匹配完成 resumeId={} score={} level={}", resumeId, match.getScore(), match.getLevel());

        Map<String, Object> data = new HashMap<>();
        data.put("success", true);
        data.put("match", match);
        data.put("raw", result.getData());
        data.put("debugUrl", result.getDebugUrl());
        data.put("cost", result.getCost());
        return data;
    }

    public List<JobMatch> list() {
        return jobMatchMapper.findAll();
    }

    public JobMatch getById(Integer id) {
        JobMatch match = jobMatchMapper.findById(id);
        if (match == null) {
            throw new IllegalArgumentException("匹配记录不存在：" + id);
        }
        return match;
    }

    /** 删除一条匹配记录 */
    public void delete(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("请指定要删除的匹配记录 id");
        }
        if (jobMatchMapper.findById(id) == null) {
            throw new IllegalArgumentException("匹配记录不存在：" + id);
        }
        jobMatchMapper.deleteById(id);
        log.info("删除匹配记录 id={}", id);
    }
}
