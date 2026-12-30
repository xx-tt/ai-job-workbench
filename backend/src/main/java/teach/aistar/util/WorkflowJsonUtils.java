package teach.aistar.util;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 工作流返回值的解析工具
 * <p>
 * 扣子结束节点的返回有三种常见形态，这里统一兼容：
 * 1. {"output_list":[{...},{...}]}
 * 2. [{...},{...}]
 * 3. {"score":85, ...}（直接是扁平对象）
 */
public final class WorkflowJsonUtils {

    private static final Logger log = LoggerFactory.getLogger(WorkflowJsonUtils.class);

    private WorkflowJsonUtils() {
    }

    /** 把任意返回值转成 JSONObject，不是对象就返回 null */
    public static JSONObject asObject(Object data) {
        if (data instanceof JSONObject object) {
            return object;
        }
        if (data instanceof String text) {
            try {
                return JSON.parseObject(text);
            } catch (Exception e) {
                log.warn("返回内容不是 JSON 对象：{}", text);
            }
        }
        return null;
    }

    /** 从返回值中取一个数组：优先取指定 key，其次把顶层数组当结果 */
    public static JSONArray asArray(Object data, String arrayKey) {
        if (data instanceof JSONArray array) {
            return array;
        }
        if (data instanceof String text) {
            try {
                Object parsed = JSON.parse(text);
                return asArray(parsed, arrayKey);
            } catch (Exception e) {
                return null;
            }
        }
        JSONObject object = asObject(data);
        if (object == null) {
            return null;
        }
        JSONArray array = object.getJSONArray(arrayKey);
        if (array != null) {
            return array;
        }
        // 兜底：对象里只有一个数组字段时，直接取它
        for (String key : object.keySet()) {
            Object value = object.get(key);
            if (value instanceof JSONArray only) {
                return only;
            }
        }
        return null;
    }

    /** 把「JSON 数组字符串 / JSONArray / 单个字符串」统一转成 List&lt;String&gt; */
    public static List<String> toStringList(Object value) {
        List<String> list = new ArrayList<>();
        if (value == null) {
            return list;
        }
        if (value instanceof JSONArray array) {
            for (Object item : array) {
                if (item != null) {
                    list.add(String.valueOf(item));
                }
            }
            return list;
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return list;
        }
        if (text.startsWith("[")) {
            try {
                JSONArray array = JSON.parseArray(text);
                for (Object item : array) {
                    if (item != null) {
                        list.add(String.valueOf(item));
                    }
                    }
                return list;
            } catch (Exception ignored) {
                // 解析失败就按普通文本处理
            }
        }
        list.add(text);
        return list;
    }

    /** 安全取字符串 */
    public static String getString(JSONObject object, String key, String defaultValue) {
        if (object == null) {
            return defaultValue;
        }
        String value = object.getString(key);
        return value == null ? defaultValue : value;
    }

    /** 安全取整数 */
    public static Integer getInt(JSONObject object, String key) {
        if (object == null) {
            return null;
        }
        try {
            return object.getInteger(key);
        } catch (Exception e) {
            return null;
        }
    }

    /** 任意对象转 JSON 字符串（落库用） */
    public static String toJsonString(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String text) {
            return text;
        }
        try {
            return JSON.toJSONString(value);
        } catch (Exception e) {
            return String.valueOf(value);
        }
    }
}
