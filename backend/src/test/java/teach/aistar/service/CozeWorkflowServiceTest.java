package teach.aistar.service;

import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;
import teach.aistar.config.CozeProperties;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** 新版 /v1/workflow/run 请求体构造的纯单测 */
class CozeWorkflowServiceTest {

    @Test
    void buildBodyLegacyConfig() {
        CozeProperties p = new CozeProperties();
        JSONObject body = CozeWorkflowService.buildRunBody("7709417727047614498",
                Map.of("resume_text", "abc", "jd_text", "jd"), p);
        assertEquals("7709417727047614498", body.getString("workflow_id"));
        assertEquals("abc", body.getJSONObject("parameters").getString("resume_text"));
        assertFalse(body.containsKey("app_id"));
        assertFalse(body.containsKey("workflow_version"));
        assertFalse(body.containsKey("connector_id"));
        assertFalse(body.containsKey("is_async"));
    }

    @Test
    void buildBodyWithNewPlatformParams() {
        CozeProperties p = new CozeProperties();
        p.setAppId("743996105122521");
        p.setWorkflowVersion("v0.0.5");
        p.setConnectorId("1024");
        p.setAsyncMode(true);
        JSONObject body = CozeWorkflowService.buildRunBody("7709417727047614498", null, p);
        assertEquals("743996105122521", body.getString("app_id"));
        assertEquals("v0.0.5", body.getString("workflow_version"));
        assertEquals("1024", body.getString("connector_id"));
        assertTrue(body.getBooleanValue("is_async"));
        assertTrue(body.getJSONObject("parameters").isEmpty());
    }

    @Test
    void ignoreUnresolvedPlaceholders() {
        CozeProperties p = new CozeProperties();
        p.setAppId("${COZE_APP_ID:}");
        p.setConnectorId(" ${COZE_CONNECTOR_ID:} ");
        JSONObject body = CozeWorkflowService.buildRunBody("1234567890123456789", Map.of(), p);
        assertFalse(body.containsKey("app_id"));
        assertFalse(body.containsKey("connector_id"));
    }
}
