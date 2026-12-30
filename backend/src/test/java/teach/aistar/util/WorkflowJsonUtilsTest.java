package teach.aistar.util;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工作流返回值兼容工具测试：覆盖三种扣子结束节点输出形态
 */
class WorkflowJsonUtilsTest {

    @Test
    void asObjectShouldParseStringAndPassThroughObject() {
        JSONObject fromString = WorkflowJsonUtils.asObject("{\"score\":85}");
        assertNotNull(fromString);
        assertEquals(85, WorkflowJsonUtils.getInt(fromString, "score"));

        JSONObject original = new JSONObject();
        original.put("level", "较高");
        assertSame(original, WorkflowJsonUtils.asObject(original));
        assertEquals("默认", WorkflowJsonUtils.getString(null, "level", "默认"));
    }

    @Test
    void asArrayShouldHandleAllThreeShapes() {
        JSONArray fromTopLevel = WorkflowJsonUtils.asArray("[{\"title\":\"Java\"}]", "recommend_jobs");
        assertEquals(1, fromTopLevel.size());

        JSONArray fromWrapped = WorkflowJsonUtils.asArray("{\"output_list\":[{\"xingming\":\"张三\"}]}", "output_list");
        assertEquals(1, fromWrapped.size());
        assertEquals("张三", fromWrapped.getJSONObject(0).getString("xingming"));

        JSONArray fromSingleArrayField = WorkflowJsonUtils.asArray(
                "{\"recommend_jobs\":[{\"title\":\"AI 应用\"}]}", "other_key");
        assertEquals(1, fromSingleArrayField.size());

        assertNull(WorkflowJsonUtils.asArray(null, "any"));
        assertNull(WorkflowJsonUtils.asArray("not json", "any"));
    }

    @Test
    void toStringListShouldAcceptArrayJsonStringAndPlainText() {
        assertEquals(List.of("Java", "Spring"), WorkflowJsonUtils.toStringList("[\"Java\",\"Spring\"]"));
        assertEquals(List.of("补齐 RAG"), WorkflowJsonUtils.toStringList("补齐 RAG"));
        assertTrue(WorkflowJsonUtils.toStringList(null).isEmpty());
    }
}
