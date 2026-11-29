package application;

import java.security.SecureRandom;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 兼容模式网页短码：8 位数字，与 App PIN / ts:// 无关。
 * 错码爆发写入网页黑名单。
 */
public final class WebShortCode {
    public static final int LENGTH = 8;
    /** 滑动窗口内失败次数上限。 */
    private static final int FAIL_MAX = 8;
    private static final long FAIL_WINDOW_MS = 60_000L;

    private static final ConcurrentHashMap<String, FailBucket> FAILS = new ConcurrentHashMap<>();

    private WebShortCode() {
    }

    public static String newCode(SecureRandom rng) {
        SecureRandom r = rng == null ? new SecureRandom() : rng;
        char[] c = new char[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            c[i] = (char) ('0' + r.nextInt(10));
        }
        return new String(c);
    }

    public static boolean looksCode(String raw) {
        if (raw == null || raw.length() != LENGTH) {
            return false;
        }
        for (int i = 0; i < LENGTH; i++) {
            char ch = raw.charAt(i);
            if (ch < '0' || ch > '9') {
                return false;
            }
        }
        return true;
    }

    /** 成功认码后清掉该 IP 的失败计数。 */
    public static void clearFails(String host) {
        if (host == null || host.isBlank()) {
            return;
        }
        FAILS.remove(host.trim());
    }

    /**
     * 记一次错码。若达爆发阈值则拉黑并返回 true（调用方应回 403）。
     */
    public static boolean noteFailAndMaybeBlacklist(String host) {
        if (host == null || host.isBlank() || "未知".equals(host)) {
            return false;
        }
        String h = host.trim();
        long now = System.currentTimeMillis();
        sweep(now);
        FailBucket b = FAILS.compute(h, (k, old) -> {
            if (old == null || now - old.windowStart >= FAIL_WINDOW_MS) {
                return new FailBucket(now, 1);
            }
            old.count++;
            return old;
        });
        if (b.count < FAIL_MAX) {
            return false;
        }
        FAILS.remove(h);
        UserConfig.addWebBlacklist(h);
        WebBridge.dropBlacklisted();
        WebBridgeA.dropBlacklisted();
        return true;
    }

    private static void sweep(long now) {
        if (FAILS.size() < 64) {
            return;
        }
        Iterator<Map.Entry<String, FailBucket>> it = FAILS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, FailBucket> e = it.next();
            if (now - e.getValue().windowStart >= FAIL_WINDOW_MS) {
                it.remove();
            }
        }
    }

    private static final class FailBucket {
        final long windowStart;
        int count;

        FailBucket(long windowStart, int count) {
            this.windowStart = windowStart;
            this.count = count;
        }
    }
}
