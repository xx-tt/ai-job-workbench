package teach.aistar.service;

import org.junit.jupiter.api.Test;
import teach.aistar.config.CozeProperties;
import teach.aistar.mapper.PromptEvalCaseMapper;
import teach.aistar.mapper.PromptEvalRunMapper;
import teach.aistar.mapper.PromptVersionMapper;
import teach.aistar.model.PromptEvalCase;
import teach.aistar.model.PromptEvalRun;
import teach.aistar.model.PromptVersion;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Prompt 评测台服务测试：验证样例模式端到端评测、统计与落库
 */
class PromptLabServiceTest {

    @Test
    void runEvalShouldEvaluateCasesAndPersistResults() {
        PromptVersionMapper versionMapper = mock(PromptVersionMapper.class);
        PromptEvalCaseMapper caseMapper = mock(PromptEvalCaseMapper.class);
        PromptEvalRunMapper runMapper = mock(PromptEvalRunMapper.class);
        CozeWorkflowService workflowService = mock(CozeWorkflowService.class);
        CozeProperties properties = new CozeProperties();

        PromptVersion version = new PromptVersion();
        version.setId(1);
        version.setScene("W2");
        version.setVersion("v1.1");
        version.setStatus("active");
        version.setConstraintsJson("{\"requiredFields\":[\"score\",\"level\",\"hit_points\",\"gap_points\",\"suggestion\"],"
                + "\"arrayFields\":[\"hit_points\"],\"intRange\":{\"score\":[0,100]}}");

        PromptEvalCase good = new PromptEvalCase();
        good.setId(10);
        good.setScene("W2");
        good.setName("正常打分");
        good.setSampleOutput("{\"score\":86,\"level\":\"较高\",\"hit_points\":[\"Java\"],\"gap_points\":[],\"suggestion\":\"补强\"}");
        good.setExpectedJson("{\"minCompliance\":100}");

        PromptEvalCase bad = new PromptEvalCase();
        bad.setId(11);
        bad.setScene("W2");
        bad.setName("空命中点回归");
        bad.setSampleOutput("{\"score\":86,\"level\":\"较高\",\"hit_points\":[],\"gap_points\":[],\"suggestion\":\"补强\"}");
        bad.setExpectedJson("{\"expectFail\":true,\"issueContains\":\"empty_array\"}");

        when(versionMapper.findByScene("W2")).thenReturn(List.of(version));
        when(caseMapper.findByScene("W2")).thenReturn(List.of(good, bad));

        PromptLabService service = new PromptLabService(
                versionMapper, caseMapper, runMapper, workflowService, properties);
        Map<String, Object> result = service.runEval("W2", null, "sample");

        assertEquals(2, result.get("total"));
        assertEquals(2, result.get("passed"), "两个用例均满足各自期望断言");
        assertEquals(100, result.get("passRate"));
        assertTrue(((Number) result.get("avgCompliance")).intValue() >= 80);
        verify(runMapper, times(2)).save(any(PromptEvalRun.class));
        verifyNoInteractions(workflowService);
    }

    @Test
    void saveVersionShouldRejectDuplicate() {
        PromptVersionMapper versionMapper = mock(PromptVersionMapper.class);
        PromptEvalCaseMapper caseMapper = mock(PromptEvalCaseMapper.class);
        PromptEvalRunMapper runMapper = mock(PromptEvalRunMapper.class);
        PromptLabService service = new PromptLabService(
                versionMapper, caseMapper, runMapper, mock(CozeWorkflowService.class), new CozeProperties());

        PromptVersion existing = new PromptVersion();
        existing.setScene("W1");
        existing.setVersion("v1.2");
        when(versionMapper.findByScene("W1")).thenReturn(List.of(existing));

        PromptVersion duplicate = new PromptVersion();
        duplicate.setScene("W1");
        duplicate.setVersion("v1.2");
        duplicate.setTitle("重复版本");
        assertThrows(IllegalArgumentException.class, () -> service.saveVersion(duplicate));

        PromptVersion fresh = new PromptVersion();
        fresh.setScene("W1");
        fresh.setVersion("v1.3");
        fresh.setTitle("新版本");
        service.saveVersion(fresh);
        verify(versionMapper, times(1)).save(any(PromptVersion.class));
    }
}
