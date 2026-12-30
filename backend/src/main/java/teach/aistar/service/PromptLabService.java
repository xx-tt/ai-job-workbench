package teach.aistar.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.PromptEvalCaseMapper;
import teach.aistar.mapper.PromptEvalRunMapper;
import teach.aistar.mapper.PromptVersionMapper;
import teach.aistar.model.PromptEvalCase;
import teach.aistar.model.PromptEvalRun;
import teach.aistar.model.PromptVersion;
import teach.aistar.model.WorkflowRunResult;
import teach.aistar.util.PromptContractValidator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Prompt 版本与输出契约评测台。
 * <p>
 * 两种评测模式：
 * <ul>
 *   <li>sample（默认）：对用例保存的样例输出跑本地规则评测，离线可跑、便于回归；</li>
 *   <li>live：样例输出为空时调用真实扣子工作流，再对真实输出做同样的契约校验。</li>
 * </ul>
 */
@Service
public class PromptLabService {

    private static final Logger log = LoggerFactory.getLogger(PromptLabService.class);

    private final PromptVersionMapper versionMapper;
    private final PromptEvalCaseMapper caseMapper;
    private final PromptEvalRunMapper runMapper;
    private final CozeWorkflowService workflowService;
    private final CozeProperties cozeProperties;

    public PromptLabService(PromptVersionMapper versionMapper, PromptEvalCaseMapper caseMapper,
                            PromptEvalRunMapper runMapper, CozeWorkflowService workflowService,
                            CozeProperties cozeProperties) {
        this.versionMapper = versionMapper;
        this.caseMapper = caseMapper;
        this.runMapper = runMapper;
        this.workflowService = workflowService;
        this.cozeProperties = cozeProperties;
    }

    /** 评测台总览 */
    public Map<String, Object> overview() {
        List<PromptEvalRun> recent = runMapper.findRecent(200);
        long passed = recent.stream().filter(r -> Integer.valueOf(1).equals(r.getPassed())).count();
        double avgCompliance = recent.stream()
                .mapToInt(r -> r.getComplianceRate() == null ? 0 : r.getComplianceRate())
                .average().orElse(0);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("versionCount", nullToZero(versionMapper.count()));
        data.put("caseCount", nullToZero(caseMapper.count()));
        data.put("runCount", nullToZero(runMapper.count()));
        data.put("recentPassRate", recent.isEmpty() ? 0 : (int) Math.round(passed * 100.0 / recent.size()));
        data.put("avgCompliance", (int) Math.round(avgCompliance));
        data.put("byScene", runMapper.statsByScene());
        return data;
    }

    public List<PromptVersion> listVersions(String scene) {
        return isBlank(scene) ? versionMapper.findAll() : versionMapper.findByScene(scene);
    }

    public List<PromptEvalCase> listCases(String scene) {
        return isBlank(scene) ? caseMapper.findAll() : caseMapper.findByScene(scene);
    }

    public List<PromptEvalRun> recentRuns(int limit) {
        return runMapper.findRecent(Math.min(Math.max(limit, 1), 100));
    }

    /** 新增 Prompt 版本，同场景同版本号不允许重复 */
    public PromptVersion saveVersion(PromptVersion version) {
        if (version == null || isBlank(version.getScene()) || isBlank(version.getVersion())
                || isBlank(version.getTitle())) {
            throw new IllegalArgumentException("场景、版本号、版本说明均不能为空");
        }
        boolean exists = versionMapper.findByScene(version.getScene().trim()).stream()
                .anyMatch(v -> version.getVersion().trim().equals(v.getVersion()));
        if (exists) {
            throw new IllegalArgumentException("该场景已存在同名版本：" + version.getVersion());
        }
        version.setScene(version.getScene().trim().toUpperCase());
        version.setVersion(version.getVersion().trim());
        version.setTitle(version.getTitle().trim());
        if (isBlank(version.getStatus())) {
            version.setStatus("active");
        }
        versionMapper.save(version);
        return version;
    }

    /** 新增评测用例 */
    public PromptEvalCase saveCase(PromptEvalCase evalCase) {
        if (evalCase == null || isBlank(evalCase.getScene()) || isBlank(evalCase.getName())) {
            throw new IllegalArgumentException("场景与用例名称不能为空");
        }
        evalCase.setScene(evalCase.getScene().trim().toUpperCase());
        evalCase.setName(evalCase.getName().trim());
        if (isBlank(evalCase.getCaseType())) {
            evalCase.setCaseType("contract");
        }
        caseMapper.save(evalCase);
        return evalCase;
    }

    /** 切换版本启用/归档状态 */
    public int updateVersionStatus(Integer id, String status) {
        if (id == null || !List.of("active", "archive").contains(status)) {
            throw new IllegalArgumentException("参数不正确：status 需为 active 或 archive");
        }
        return versionMapper.updateStatus(id, status);
    }

    /**
     * 运行一轮评测，逐条落库并返回汇总与明细
     *
     * @param scene     为空则评测全部场景
     * @param versionId 指定版本；为空则取该场景 active 最新版本
     * @param mode      sample（默认）或 live
     */
    public Map<String, Object> runEval(String scene, Integer versionId, String mode) {
        boolean live = "live".equalsIgnoreCase(mode);
        List<PromptEvalCase> cases = isBlank(scene) ? caseMapper.findAll() : caseMapper.findByScene(scene.trim().toUpperCase());
        if (cases.isEmpty()) {
            throw new IllegalStateException("没有可评测的用例，请先执行 sql/03-prompt-lab-seed.sql 导入种子用例");
        }

        List<Map<String, Object>> details = new ArrayList<>();
        Map<String, Integer> issueCounter = new TreeMap<>();
        int passedCount = 0;
        int complianceSum = 0;
        int liveFallbacks = 0;

        for (PromptEvalCase evalCase : cases) {
            PromptVersion version = resolveVersion(evalCase.getScene(), versionId);
            String constraints = version == null ? "{}" : version.getConstraintsJson();
            String expected = evalCase.getExpectedJson();
            String inputJson = evalCase.getInputJson();
            String groundingHint = extract(inputJson, "grounding_hint");

            long start = System.currentTimeMillis();
            String output = evalCase.getSampleOutput();
            String source = "sample";
            if (live) {
                String liveOutput = callLive(evalCase.getScene(), inputJson);
                if (liveOutput != null) {
                    output = liveOutput;
                    source = "live";
                } else {
                    liveFallbacks++;
                }
            }
            PromptContractValidator.EvalReport report = PromptContractValidator.evaluate(
                    output, constraints, expected, groundingHint);
            int cost = (int) (System.currentTimeMillis() - start);

            PromptEvalRun run = new PromptEvalRun();
            run.setVersionId(version == null ? null : version.getId());
            run.setCaseId(evalCase.getId());
            run.setScene(evalCase.getScene());
            run.setPassed(report.passed() ? 1 : 0);
            run.setComplianceRate(report.complianceRate());
            run.setIssuesJson(JSON.toJSONString(report.issues()));
            run.setRawOutput(abbreviate(report.normalizedJson(), 600));
            run.setCostMs(cost);
            try {
                runMapper.save(run);
            } catch (Exception e) {
                log.warn("评测记录落库失败：{}", e.getMessage());
            }

            if (report.passed()) {
                passedCount++;
            }
            complianceSum += report.complianceRate();
            for (String issue : report.issues()) {
                String key = issue.contains(":") ? issue.substring(0, issue.indexOf(':')) : issue;
                issueCounter.merge(key, 1, Integer::sum);
            }

            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("caseId", evalCase.getId());
            detail.put("caseName", evalCase.getName());
            detail.put("caseType", evalCase.getCaseType());
            detail.put("scene", evalCase.getScene());
            detail.put("version", version == null ? "" : version.getVersion());
            detail.put("source", source);
            detail.put("passed", report.passed());
            detail.put("complianceRate", report.complianceRate());
            detail.put("issues", report.issues());
            detail.put("outputPreview", abbreviate(report.normalizedJson(), 220));
            detail.put("costMs", cost);
            details.add(detail);
        }

        List<Map<String, Object>> topIssues = issueCounter.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(6)
                .map(e -> Map.<String, Object>of("issue", e.getKey(), "count", e.getValue()))
                .collect(Collectors.toList());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", live ? "live" : "sample");
        result.put("total", cases.size());
        result.put("passed", passedCount);
        result.put("passRate", (int) Math.round(passedCount * 100.0 / cases.size()));
        result.put("avgCompliance", (int) Math.round(complianceSum * 1.0 / cases.size()));
        result.put("liveFallbacks", liveFallbacks);
        result.put("topIssues", topIssues);
        result.put("details", details);
        return result;
    }

    private PromptVersion resolveVersion(String scene, Integer versionId) {
        if (versionId != null) {
            return versionMapper.findById(versionId);
        }
        return versionMapper.findByScene(scene).stream()
                .filter(v -> "active".equals(v.getStatus()))
                .findFirst().orElse(null);
    }

    /** live 模式调用真实工作流；未配置或调用失败时返回 null，回退到样例输出 */
    private String callLive(String scene, String inputJson) {
        String workflowId = switch (scene == null ? "" : scene.toUpperCase()) {
            case "W1" -> cozeProperties.getWorkFlowResumeId();
            case "W2" -> cozeProperties.getWorkFlowMatchId();
            case "W3" -> cozeProperties.getWorkFlowInterviewId();
            case "W4" -> cozeProperties.getWorkFlowReportId();
            case "W5" -> cozeProperties.getWorkFlowCareerId();
            default -> null;
        };
        if (isBlank(workflowId) || isBlank(cozeProperties.getToken())) {
            return null;
        }
        try {
            JSONObject input = parseObjectOrEmpty(inputJson);
            Map<String, Object> params = new LinkedHashMap<>();
            for (String key : input.keySet()) {
                params.put(key, input.get(key));
            }
            WorkflowRunResult result = workflowService.run(workflowId, params);
            return result.getData() == null ? null : result.getRawData();
        } catch (Exception e) {
            log.warn("live 评测调用 {} 工作流失败，回退样例输出：{}", scene, e.getMessage());
            return null;
        }
    }

    private static String extract(String json, String key) {
        return parseObjectOrEmpty(json).getString(key);
    }

    private static JSONObject parseObjectOrEmpty(String json) {
        if (isBlank(json)) {
            return new JSONObject();
        }
        try {
            JSONObject obj = JSON.parseObject(json);
            return obj == null ? new JSONObject() : obj;
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private static String abbreviate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max) + "...";
    }

    private static int nullToZero(Integer value) {
        return value == null ? 0 : value;
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
