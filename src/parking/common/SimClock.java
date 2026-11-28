package parking.common;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 시뮬레이션 시계.
 * 요금, 유예 시간, 통과 대기 30초, 장기 주차처럼 시간이 걸리는 규칙을 시연하기 위해
 * 실제 시각 대신 이 시계를 사용한다. 시뮬레이터의 "time +2h" 명령으로 시간을 앞당긴다.
 */
public final class SimClock {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static LocalDateTime now = LocalDateTime.now().withNano(0);

    private SimClock() {}

    public static synchronized LocalDateTime now() { return now; }

    public static synchronized void advance(Duration d) { now = now.plus(d); }

    public static String format(LocalDateTime t) { return t == null ? "-" : t.format(FMT); }

    public static String nowText() { return format(now()); }
}
