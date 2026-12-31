package teach.aistar.auth;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败节流（防暴力破解）：
 * <p>
 * 以「用户名 + 来源 IP」为键，15 分钟滑动窗口内累计失败达到阈值即锁定 15 分钟；
 * 登录成功立即清零。进程内存储，重启清零——部署到多实例时需换共享存储（阶段③）。
 * <p>
 * 阈值取 10 次：明显低于正常用户的失误次数，又能把在线爆破速度压到每 15 分钟 10 次。
 */
@Component
public class LoginAttemptService {

    /** 窗口内允许的最大失败次数 */
    public static final int MAX_FAILURES = 10;
    /** 窗口与锁定时长（毫秒） */
    static final long WINDOW_MS = 15 * 60 * 1000L;

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    /** 该键当前是否处于锁定状态 */
    public boolean isBlocked(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        Attempt attempt = attempts.get(key);
        if (attempt == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - attempt.windowStart >= WINDOW_MS) {
            // 窗口已过，旧记录视为失效（由 recordFailure 惰性清理）
            return false;
        }
        return attempt.failCount >= MAX_FAILURES;
    }

    /** 记录一次失败：窗口过期则重新起算 */
    public void recordFailure(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        long now = System.currentTimeMillis();
        attempts.compute(key, (k, old) -> {
            if (old == null || now - old.windowStart >= WINDOW_MS) {
                return new Attempt(now);
            }
            old.failCount++;
            return old;
        });
        if (attempts.size() > 1024) {
            sweepStale(now);
        }
    }
    /** 登录成功：清空该键的失败记录 */
    public void recordSuccess(String key) {
        if (key != null) {
            attempts.remove(key);
        }
    }

    /** 当前失败计数（测试与排查用） */
    public int failureCount(String key) {
        Attempt attempt = key == null ? null : attempts.get(key);
        if (attempt == null || System.currentTimeMillis() - attempt.windowStart >= WINDOW_MS) {
            return 0;
        }
        return attempt.failCount;
    }

    private void sweepStale(long now) {
        attempts.values().removeIf(a -> now - a.windowStart >= WINDOW_MS);
    }

    private static final class Attempt {
        private final long windowStart;
        private int failCount = 1;

        private Attempt(long windowStart) {
            this.windowStart = windowStart;
        }
    }
}
