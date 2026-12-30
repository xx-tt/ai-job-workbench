package teach.aistar.service;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * 进程内 TTL 缓存：给配置概览、自检结果、数据库行数统计等非实时敏感数据做短时缓存，
 * 避免设置页每次点击都打 N 条 count(*) 查询；支持按前缀失效与命中率统计。
 */
@Service
public class TtlCacheService {

    private final Map<String, Entry> store = new ConcurrentHashMap<>();
    private final AtomicLong hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();

    public <T> T get(String key, long ttlMs, Supplier<T> loader) {
        Entry hit = store.get(key);
        if (hit != null && hit.expiresAt > System.currentTimeMillis()) {
            hits.incrementAndGet();
            return (T) hit.value;
        }
        misses.incrementAndGet();
        T value = loader.get();
        if (value != null) {
            store.put(key, new Entry(value, System.currentTimeMillis() + ttlMs));
        }
        return value;
    }

    /** 按 key 前缀失效，例如 evict("system:") 清空设置页相关缓存 */
    public int evict(String prefix) {
        int removed = 0;
        for (String key : store.keySet()) {
            if (key.startsWith(prefix) && store.remove(key) != null) {
                removed++;
            }
        }
        return removed;
    }

    public void clear() {
        store.clear();
    }

    public Map<String, Object> stats() {
        long h = hits.get();
        long m = misses.get();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("entries", store.size());
        data.put("hits", h);
        data.put("misses", m);
        data.put("hitRate", h + m == 0 ? 0 : (int) Math.round(h * 100.0 / (h + m)));
        return data;
    }

    private record Entry(Object value, long expiresAt) {
    }
}
