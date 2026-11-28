package parking.common;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * 시스템 이벤트 로그.
 * 관리자 창의 입력이 깨지지 않도록 이벤트는 화면 대신 logs/system.log 파일에 기록한다.
 * 런처가 띄운 "실시간 로그" 창이 이 파일을 계속 읽어서 보여준다.
 */
public final class EventLog {
    public static final Path FILE = Path.of("logs", "system.log");
    private static PrintWriter writer;

    private EventLog() {}

    public static synchronized void init() {
        try {
            Files.createDirectories(FILE.getParent());
            writer = new PrintWriter(Files.newBufferedWriter(FILE, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING), true);
        } catch (IOException e) {
            throw new IllegalStateException("로그 파일을 열 수 없습니다: " + FILE, e);
        }
    }

    public static synchronized void log(String category, String message) {
        String line = "[" + SimClock.nowText() + "] [" + category + "] " + message;
        if (writer != null) writer.println(line);
    }
}
