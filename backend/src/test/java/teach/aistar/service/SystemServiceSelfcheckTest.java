package teach.aistar.service;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import teach.aistar.config.CozeProperties;
import teach.aistar.util.CozeApiClient;
import teach.aistar.util.CozeApiClient.CozeApiException;

import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 自检必须是真探活：PAT 失效、七牛域名不可达时，对应项要变红，不能只判「配置非空」。
 */
class SystemServiceSelfcheckTest {

    private SystemService build(JdbcTemplate jdbc, CozeApiClient client, CozeProperties props) {
        when(jdbc.queryForObject(anyString(), eq(Integer.class))).thenReturn(1);
        return new SystemService(jdbc, props, new TtlCacheService(), client, mock(CozeWorkflowService.class));
    }

    private CozeProperties props() {
        CozeProperties p = new CozeProperties();
        p.setToken("pat_unit_test_token");
        p.setWorkFlowResumeId("w1");
        p.setWorkFlowMatchId("w2");
        p.setWorkFlowInterviewId("w3");
        p.setWorkFlowReportId("w4");
        p.setWorkFlowCareerId("w5");
        p.setBotId("bot-1");
        p.setUserId("u_test");
        return p;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> item(Map<String, Object> selfcheck, String key) {
        List<Map<String, Object>> items = (List<Map<String, Object>>) selfcheck.get("items");
        return items.stream().filter(i -> key.equals(i.get("key"))).findFirst().orElseThrow();
    }

    private void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    void invalidTokenShouldTurnCozeAndBotRed() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CozeApiClient client = mock(CozeApiClient.class);
        when(client.get(anyString(), any(Duration.class)))
                .thenThrow(new CozeApiException(4100, "authentication is invalid", null, "请重新生成 PAT"));
        SystemService service = build(jdbc, client, props());

        Map<String, Object> result = service.selfcheck();

        Map<String, Object> coze = item(result, "coze");
        assertEquals(false, coze.get("ok"));
        assertTrue(String.valueOf(coze.get("detail")).contains("4100"), "detail 应带出错误码");
        assertTrue(((Number) coze.get("ms")).longValue() >= 0);

        Map<String, Object> bot = item(result, "bot");
        assertEquals(false, bot.get("ok"), "PAT 失效时助手项也要红");
        assertEquals(false, result.get("allPassed"));
    }

    @Test
    void validTokenShouldReportSpacesAndLastAssistantCall() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CozeApiClient client = mock(CozeApiClient.class);
        JSONObject data = new JSONObject();
        JSONArray spaces = new JSONArray();
        spaces.add(new JSONObject());
        data.put("items", spaces);
        JSONObject resp = new JSONObject();
        resp.put("data", data);
        when(client.get(anyString(), any(Duration.class))).thenReturn(resp);
        doReturn(List.of(new java.util.HashMap<>(Map.of(
                "status", "success",
                "create_time", "2026-12-30 21:03:05",
                "cost_ms", 5661)))).when(jdbc).queryForList(anyString());
        SystemService service = build(jdbc, client, props());

        Map<String, Object> result = service.selfcheck();

        Map<String, Object> coze = item(result, "coze");
        assertEquals(true, coze.get("ok"));
        assertTrue(String.valueOf(coze.get("detail")).contains("可访问 1 个工作空间"));

        Map<String, Object> bot = item(result, "bot");
        assertEquals(true, bot.get("ok"));
        assertTrue(String.valueOf(bot.get("detail")).contains("最近一次对话"));
        verify(client, times(1)).get(anyString(), any(Duration.class));
    }

    @Test
    void optionalQiniuFailureShouldOnlyCountAsWarning() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CozeApiClient client = mock(CozeApiClient.class);
        JSONObject data = new JSONObject();
        data.put("items", new JSONArray());
        JSONObject resp = new JSONObject();
        resp.put("data", data);
        when(client.get(anyString(), any(Duration.class))).thenReturn(resp);
        SystemService service = build(jdbc, client, props());

        Map<String, Object> result = service.selfcheck();

        assertEquals(true, result.get("allPassed"), "仅可选提示时不应判整体失败");
        assertEquals(0, result.get("failed"));
        assertEquals(5, result.get("total"), "计入通过率的只应是 5 个必检项");
        assertEquals(1, result.get("warnings"));
    }

    @Test
    void deadQiniuDomainShouldFailEvenIfConfigPresent() throws Exception {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        CozeProperties props = props();
        SystemService service = build(jdbc, mock(CozeApiClient.class), props);
        set(service, "qiniuAccessKey", "ak");
        set(service, "qiniuBucket", "bucket");
        set(service, "qiniuDomain", "http://127.0.0.1:1");

        Map<String, Object> result = service.selfcheck();

        Map<String, Object> qiniu = item(result, "qiniu");
        assertEquals(false, qiniu.get("ok"), "域名连不上就不能报绿");
        assertEquals(true, qiniu.get("optional"), "七牛是可选项，只算提示");
        assertTrue(String.valueOf(qiniu.get("detail")).contains("域名不可达"));
    }
}
