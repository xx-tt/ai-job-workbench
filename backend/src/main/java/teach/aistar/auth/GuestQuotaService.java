package teach.aistar.auth;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 访客每日 AI 体验配额：按「访客会话 id + 自然日」计数，进程内存储（重启清零）。
 * <p>
 * 访客每次点「一键体验」都会获得新的会话 id，避免两个人共用同一份配额互相挤占；
 * 阶段③的安全护栏会把这里升级为统一的配额 / 限流网关并落审计事件。
 */
@Service
public class GuestQuotaService {

    private final AuthProperties properties;
    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    public GuestQuotaService(AuthProperties properties) {
        this.properties = properties;
    }

    public int limit() {
        return Math.max(0, properties.getGuestDailyAiQuota());
    }

    /** 尝试消费一次配额：成功返回 true；扣完返回 false */
    public boolean tryConsume(String guestId) {
        if (guestId == null || guestId.isBlank()) {
            return false;
        }
        if (limit() <= 0) {
            return false;
        }
        sweepStale();
        Counter counter = counters.compute(guestId, (k, old) -> {
            String today = LocalDate.now().toString();
            if (old == null || !today.equals(old.date)) {
                return new Counter(today);
            }
            return old;
        });
        return counter.used.incrementAndGet() <= limit();
    }

    /** 今日剩余次数 */
    public int remaining(String guestId) {
        if (guestId == null || guestId.isBlank()) {
            return 0;
        }
        Counter counter = counters.get(guestId);
        if (counter == null || !LocalDate.now().toString().equals(counter.date)) {
            return limit();
        }
        return Math.max(0, limit() - counter.used.get());
    }

    public void resetAll() {
        counters.clear();
    }

    /** 计数膨胀防护：每次消费前顺手清掉非今日的旧计数（访客会话一次性、量大） */
    private void sweepStale() {
        if (counters.size() < 512) {
            return;
        }
        String today = LocalDate.now().toString();
        counters.values().removeIf(counter -> !today.equals(counter.date));
    }

    private static final class Counter {
        private final String date;
        private final AtomicInteger used = new AtomicInteger();

        private Counter(String date) {
            this.date = date;
        }
    }
}
