package parking.common;

import java.util.HashMap;
import java.util.Map;

/** 접두어별 일련번호 ID 생성기 (예: S0001, P0003). */
public final class IdGenerator {
    private static final Map<String, Integer> counters = new HashMap<>();

    private IdGenerator() {}

    public static synchronized String next(String prefix) {
        int n = counters.merge(prefix, 1, Integer::sum);
        return String.format("%s%04d", prefix, n);
    }
}
