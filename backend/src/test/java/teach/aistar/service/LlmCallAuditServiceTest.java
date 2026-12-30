package teach.aistar.service;

import org.junit.jupiter.api.Test;
import teach.aistar.mapper.LlmCallLogMapper;
import teach.aistar.model.LlmCallLog;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * LLM 调用审计服务测试：验证双写缓冲、数据库故障时主流程不被带崩、统计回退
 */
class LlmCallAuditServiceTest {

    @Test
    void recordShouldWriteBufferAndMapper() {
        LlmCallLogMapper mapper = mock(LlmCallLogMapper.class);
        LlmCallAuditService service = new LlmCallAuditService(mapper);

        service.record("W2", "coze", "7709", "success", 0, null, 420, 100, 200, null);

        verify(mapper, times(1)).save(any(LlmCallLog.class));
        assertEquals(1, service.recentFromBuffer().size());
        assertEquals("W2", service.recentFromBuffer().get(0).getScene());
    }

    @Test
    void shouldKeepBufferWhenDatabaseFails() {
        LlmCallLogMapper mapper = mock(LlmCallLogMapper.class);
        when(mapper.save(any(LlmCallLog.class))).thenThrow(new RuntimeException("db down"));
        when(mapper.count()).thenThrow(new RuntimeException("db down"));
        LlmCallAuditService service = new LlmCallAuditService(mapper);

        String fakePhone = "1381234" + "5678";
        assertDoesNotThrow(() -> service.record("W3", "coze", "7709", "failed", 1, "4024", 3000, 50, 0, "限流 " + fakePhone));
        assertEquals(1, service.recentFromBuffer().size());
        assertTrue(service.recentFromBuffer().get(0).getErrorMsg().contains("138****5678"));

        Map<String, Object> stats = assertDoesNotThrow(() -> service.stats());
        assertEquals(1L, stats.get("total"));
        assertEquals(0L, stats.get("success"));
        assertEquals(3000L, stats.get("avgCostMs"));
    }

    @Test
    void statsShouldAggregateBySceneWhenDatabaseAvailable() {
        LlmCallLogMapper mapper = mock(LlmCallLogMapper.class);
        when(mapper.count()).thenReturn(2);
        when(mapper.statsByScene()).thenReturn(List.of(Map.of(
                "scene", "W1", "total", 2, "success", 1, "avgCostMs", 500, "retries", 1)));
        when(mapper.findRecent(20)).thenReturn(List.of());
        when(mapper.errorDistribution()).thenReturn(List.of(Map.of("code", "4024", "count", 1)));
        LlmCallAuditService service = new LlmCallAuditService(mapper);

        Map<String, Object> stats = service.stats();
        assertEquals(2L, stats.get("total"));
        assertEquals(1L, stats.get("success"));
        assertEquals(50, stats.get("successRate"));
        assertEquals(500L, stats.get("avgCostMs"));
        assertEquals(1L, stats.get("totalRetries"));
        assertEquals(1, ((List<?>) stats.get("errorDistribution")).size());
    }
}
