package teach.aistar.util;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prompt 输出契约评测引擎（纯函数、无外部依赖、可单测）
 * <p>
 * 把「只输出 JSON、字段名一致、数组非空、分数区间、不编造、第一人称」这些写在 Prompt 里的
 * 软约束，转成可量化、可回归的硬校验：
 * <ol>
 *   <li>渲染 {{var}} 模板变量；</li>
 *   <li>剥离 Markdown 代码块围栏并校验纯 JSON；</li>
 *   <li>按约束 JSON 逐项检查必填字段、数组非空、枚举、数值区间；</li>
 *   <li>对历史真实问题做规则回归：幻觉机构、HR 视角错位；</li>
 *   <li>输出「字段合规率」与「是否通过」两个独立指标。</li>
 * </ol>
 * 说明：幻觉检测采用「受控机构词 + 原文包标识」轻量规则，适合轻量校验与回归测试；
 * 生产环境可替换为向量相似度或自然语言蕴含（NLI）模型，接口不变。
 */
public final class PromptContractValidator {

    private static final Pattern VARIABLE = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_]+)\\s*\\}\\}");
    private static final Pattern FENCE = Pattern.compile("(?s)^\\s*```(?:json)?\\s*(.*?)\\s*```\\s*$");

    /** 常见机构名：出现在输出中但未出现在 grounding_hint / 输入原文时判为幻觉 */
    private static final List<String> FABRICATED_ORGS = List.of(
            "字节跳动", "腾讯科技", "阿里巴巴", "美团", "百度", "京东", "华为技术", "小米科技", "微软中国"
    );

    /** HR / 招聘方视角词：与「求职者第一人称」约束冲突 */
    private static final List<String> HR_PERSPECTIVE_WORDS = List.of(
            "建议HR", "HR应", "招聘方", "贵司", "筛选候选人", "安排面试", "候选人"
    );

    private PromptContractValidator() {
    }

    public record EvalReport(boolean passed, int complianceRate, List<String> issues, String normalizedJson) {
    }

    /** 渲染 Prompt 模板中 {{var}} 占位符，未提供的变量替换为空串 */
    public static String render(String template, Map<String, String> variables) {
        if (template == null) {
            return "";
        }
        Map<String, String> vars = variables == null ? Map.of() : variables;
        Matcher matcher = VARIABLE.matcher(template);
        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String value = vars.getOrDefault(matcher.group(1), "");
            matcher.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 评测一次模型输出
     *
     * @param output          待评测的模型输出
     * @param constraintsJson 输出契约 JSON（requiredFields / arrayFields / enumFields / intRange / rules）
     * @param expectedJson    用例断言（expectFail / minCompliance / issueContains）
     * @param groundingHint   原文包标识，用于幻觉回归；可为空
     */
    public static EvalReport evaluate(String output, String constraintsJson, String expectedJson, String groundingHint) {
        List<String> issues = new ArrayList<>();
        JSONObject expected = parseObjectOrEmpty(expectedJson);
        JSONObject constraints = parseObjectOrEmpty(constraintsJson);

        if (output == null || output.isBlank()) {
            issues.add("empty_output");
            return finish(false, 0, issues, "", expected);
        }

        String trimmed = output.trim();
        boolean fenced = FENCE.matcher(trimmed).matches();
        if (fenced) {
            issues.add("code_fence");
        }
        String candidate = fenced ? FENCE.matcher(trimmed).replaceAll("$1").trim() : trimmed;

        JSONObject data;
        try {
            data = JSON.parseObject(candidate);
        } catch (Exception e) {
            data = null;
        }
        if (data == null) {
            issues.add("invalid_json");
            return finish(false, 0, issues, candidate, expected);
        }

        int checks = 0;
        int failed = 0;

        // 1) 必填字段：允许空字符串（项目契约「找不到填空字符串，不编造」），但不允许字段缺失或 null
        JSONArray required = constraints.getJSONArray("requiredFields");
        if (required != null) {
            for (Object item : required) {
                String key = String.valueOf(item);
                checks++;
                if (!data.containsKey(key) || data.get(key) == null) {
                    failed++;
                    issues.add("missing_field:" + key);
                }
            }
        }

        // 2) 数组字段：类型必须为数组且非空（防止 W3 出题空数组）
        JSONArray arrays = constraints.getJSONArray("arrayFields");
        if (arrays != null) {
            for (Object item : arrays) {
                String key = String.valueOf(item);
                checks++;
                Object value = data.get(key);
                if (!(value instanceof JSONArray arr)) {
                    failed++;
                    issues.add("wrong_type:" + key);
                } else if (arr.isEmpty()) {
                    failed++;
                    issues.add("empty_array:" + key);
                }
            }
        }

        // 3) 枚举字段：level 等必须落在约定取值内
        JSONObject enums = constraints.getJSONObject("enumFields");
        if (enums != null) {
            for (String key : enums.keySet()) {
                JSONArray allowed = enums.getJSONArray(key);
                if (allowed == null || allowed.isEmpty()) {
                    continue;
                }
                checks++;
                String actual = data.getString(key);
                boolean matched = false;
                for (Object ok : allowed) {
                    if (String.valueOf(ok).equals(actual)) {
                        matched = true;
                        break;
                    }
                }
                if (!matched) {
                    failed++;
                    issues.add("invalid_enum:" + key);
                }
            }
        }

        // 4) 整数区间：如 score ∈ [0, 100]
        JSONObject intRanges = constraints.getJSONObject("intRange");
        if (intRanges != null) {
            for (String key : intRanges.keySet()) {
                JSONArray range = intRanges.getJSONArray(key);
                if (range == null || range.size() < 2) {
                    continue;
                }
                checks++;
                Integer value = data.getInteger(key);
                int min = range.getIntValue(0);
                int max = range.getIntValue(1);
                if (value == null || value < min || value > max) {
                    failed++;
                    issues.add("int_range:" + key);
                }
            }
        }

        // 5) 语义规则回归
        JSONArray rules = constraints.getJSONArray("rules");
        if (rules != null && rules.contains("grounded_in_context")) {
            String context = groundingHint == null ? "" : groundingHint;
            for (String org : FABRICATED_ORGS) {
                if (candidate.contains(org) && !context.contains(org)) {
                    checks++;
                    failed++;
                    issues.add("grounding:" + org);
                }
            }
        }
        if (rules != null && rules.contains("first_person")) {
            checks++;
            boolean hrView = HR_PERSPECTIVE_WORDS.stream().anyMatch(candidate::contains);
            boolean firstPerson = candidate.contains("我");
            if (hrView && !firstPerson) {
                failed++;
                issues.add("first_person:violation");
            }
        }

        int complianceRate = checks == 0
                ? (issues.isEmpty() ? 100 : 0)
                : (int) Math.round((checks - failed) * 100.0 / checks);
        boolean semanticOk = issues.stream().noneMatch(
                i -> i.startsWith("code_fence") || i.startsWith("invalid_json")
                        || i.startsWith("grounding:") || i.startsWith("first_person:"));
        boolean fieldOk = issues.stream().noneMatch(
                i -> i.equals("empty_output") || i.startsWith("missing_field:")
                        || i.startsWith("wrong_type:") || i.startsWith("empty_array:")
                        || i.startsWith("invalid_enum:") || i.startsWith("int_range:"));
        return finish(semanticOk && fieldOk, complianceRate, issues, data.toJSONString(), expected);
    }

    private static EvalReport finish(boolean basePassed, int rate, List<String> issues,
                                     String normalized, JSONObject expected) {
        boolean passed = basePassed;
        if (expected.getBooleanValue("expectFail")) {
            passed = !passed;
        }
        if (expected.containsKey("minCompliance")) {
            passed = passed && rate >= expected.getIntValue("minCompliance");
        }
        String issueContains = expected.getString("issueContains");
        if (issueContains != null && !issueContains.isBlank()) {
            passed = passed && issues.stream().anyMatch(i -> i.contains(issueContains));
        }
        return new EvalReport(passed, rate, List.copyOf(issues), normalized);
    }

    private static JSONObject parseObjectOrEmpty(String json) {
        if (json == null || json.isBlank()) {
            return new JSONObject();
        }
        try {
            JSONObject obj = JSON.parseObject(json);
            return obj == null ? new JSONObject() : obj;
        } catch (Exception e) {
            return new JSONObject();
        }
    }
}
