package teach.aistar.util;

import org.junit.jupiter.api.Test;
import teach.aistar.util.PromptContractValidator.EvalReport;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Prompt 输出契约评测引擎单元测试：覆盖字段合规性、代码块包裹、数组空值与历史幻觉回归
 */
class PromptContractValidatorTest {

    private static final String W1 = """
            {"requiredFields":["xingming","lianxi","youxiang","beijing","jingli","youshi"],
             "rules":["no_code_fence","pure_json","no_fabrication"]}
            """;
    private static final String W2 = """
            {"requiredFields":["score","level","hit_points","gap_points","suggestion"],
             "arrayFields":["hit_points"],
             "enumFields":{"level":["很高","较高","一般","偏低"]},
             "intRange":{"score":[0,100]},
             "rules":["no_code_fence","pure_json"]}
            """;
    private static final String W3 = """
            {"requiredFields":["questions"],"arrayFields":["questions"],
             "rules":["no_code_fence","pure_json","grounded_in_context"]}
            """;
    private static final String W4 = """
            {"requiredFields":["summary","highlights","todos","risk"],
             "arrayFields":["highlights","todos"],
             "rules":["no_code_fence","pure_json","first_person"]}
            """;

    @Test
    void renderShouldReplaceVariablesAndKeepUnknownAsEmpty() {
        String rendered = PromptContractValidator.render(
                "依据 {{resume}} 与 {{jd}} 输出 {{unknown}}", Map.of("resume", "简历A", "jd", "岗位B"));
        assertEquals("依据 简历A 与 岗位B 输出 ", rendered);
    }

    @Test
    void completeW1OutputShouldPassWithFullCompliance() {
        String output = "{\"xingming\":\"张三\",\"lianxi\":\"\",\"youxiang\":\"\",\"beijing\":\"本科\",\"jingli\":\"\",\"youshi\":\"\"}";
        EvalReport report = PromptContractValidator.evaluate(output, W1, "{\"minCompliance\":100}", "");
        assertTrue(report.passed());
        assertEquals(100, report.complianceRate());
        assertTrue(report.issues().isEmpty());
    }

    @Test
    void codeFenceShouldFailEvenWhenFieldsAreComplete() {
        String output = "```json\n{\"xingming\":\"张三\",\"lianxi\":\"\",\"youxiang\":\"\",\"beijing\":\"\",\"jingli\":\"\",\"youshi\":\"\"}\n```";
        EvalReport report = PromptContractValidator.evaluate(output, W1, "{\"expectFail\":true,\"issueContains\":\"code_fence\"}", "");
        assertTrue(report.passed(), "expectFail 断言应命中 code_fence");
        assertTrue(report.issues().stream().anyMatch(i -> i.contains("code_fence")));
        assertEquals(100, report.complianceRate(), "字段名都齐全，合规率仍应为 100");
    }

    @Test
    void missingFieldsAndInvalidJsonShouldBeReported() {
        EvalReport missing = PromptContractValidator.evaluate("{\"xingming\":\"李四\"}", W1, "{}", "");
        assertFalse(missing.passed());
        assertEquals(5, missing.issues().stream().filter(i -> i.startsWith("missing_field:")).count());

        EvalReport broken = PromptContractValidator.evaluate("不是 JSON", W1, "{}", "");
        assertFalse(broken.passed());
        assertEquals(0, broken.complianceRate());
        assertTrue(broken.issues().contains("invalid_json"));
    }

    @Test
    void scoreRangeEnumAndEmptyArrayShouldBeCaught() {
        String bad = "{\"score\":138,\"level\":\"完美\",\"hit_points\":[],\"gap_points\":[],\"suggestion\":\"补强\"}";
        EvalReport report = PromptContractValidator.evaluate(bad, W2, "{}", "");
        assertFalse(report.passed());
        assertTrue(report.issues().contains("int_range:score"));
        assertTrue(report.issues().contains("invalid_enum:level"));
        assertTrue(report.issues().contains("empty_array:hit_points"));

        String good = "{\"score\":86,\"level\":\"较高\",\"hit_points\":[\"Java\"],\"gap_points\":[],\"suggestion\":\"补强\"}";
        EvalReport ok = PromptContractValidator.evaluate(good, W2, "{\"minCompliance\":100}", "");
        assertTrue(ok.passed());
        assertEquals(100, ok.complianceRate());
    }

    @Test
    void hallucinationAndHrPerspectiveShouldBeCaught() {
        String hallucinated = "{\"questions\":[{\"question\":\"介绍你在字节跳动的实习\",\"reference\":\"实习\"}]}";
        EvalReport r1 = PromptContractValidator.evaluate(hallucinated, W3, "{\"expectFail\":true,\"issueContains\":\"grounding\"}",
                "原文仅包含：AI 求职工作台、Spring Boot");
        assertTrue(r1.passed(), "expectFail 断言应命中 grounding");
        assertTrue(r1.issues().stream().anyMatch(i -> i.startsWith("grounding:")));

        String hrView = "{\"summary\":\"建议HR尽快安排面试\",\"highlights\":[\"匹配度高\"],\"todos\":[\"筛选候选人\"],\"risk\":\"\"}";
        EvalReport r2 = PromptContractValidator.evaluate(hrView, W4, "{\"expectFail\":true,\"issueContains\":\"first_person\"}", "");
        assertTrue(r2.passed(), "expectFail 断言应命中 first_person");
        assertTrue(r2.issues().contains("first_person:violation"));
    }
}
