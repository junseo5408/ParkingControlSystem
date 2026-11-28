package parking.common;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/**
 * 콘솔 입출력 공통 함수.
 * Windows 한글 콘솔(MS949)에서도 차량번호 같은 한글이 깨지지 않도록 콘솔 문자셋을 그대로 사용한다.
 */
public final class ConsoleIO {
    private static final Charset CHARSET = System.console() != null ? System.console().charset() : Charset.defaultCharset();
    private static final Scanner IN = new Scanner(System.in, CHARSET);
    public static final PrintStream OUT = new PrintStream(new FileOutputStream(FileDescriptor.out), true, CHARSET);
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private ConsoleIO() {}

    public static void println(String s) { OUT.println(s); }

    public static String readLine(String prompt) {
        OUT.print(prompt);
        OUT.flush();
        if (!IN.hasNextLine()) {            // 입력 스트림 종료(Ctrl+Z / Ctrl+D) → 프로그램 종료
            OUT.println();
            System.exit(0);
        }
        return IN.nextLine().trim();
    }

    /** 비밀번호 입력 (콘솔이면 화면에 보이지 않게). */
    public static String readPassword(String prompt) {
        if (System.console() != null) {
            char[] pw = System.console().readPassword(prompt);
            return pw == null ? "" : new String(pw);
        }
        return readLine(prompt);
    }

    /** 빈 값이면 다시 묻는다. */
    public static String readRequired(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (!s.isEmpty()) return s;
            println("  값을 입력하세요.");
        }
    }

    public static int readInt(String prompt, int min, int max) {
        while (true) {
            String s = readLine(prompt);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException ignored) { }
            println("  " + min + " ~ " + max + " 사이의 숫자를 입력하세요.");
        }
    }

    public static boolean confirm(String prompt) {
        return readLine(prompt + " (y/n): ").equalsIgnoreCase("y");
    }

    /** 형식: yyyy-MM-dd HH:mm, 빈 값이면 null. */
    public static LocalDateTime readDateTime(String prompt, boolean optional) {
        while (true) {
            String s = readLine(prompt + " [yyyy-MM-dd HH:mm]: ");
            if (s.isEmpty() && optional) return null;
            try {
                return LocalDateTime.parse(s, DT);
            } catch (DateTimeParseException e) {
                println("  날짜 형식이 올바르지 않습니다. 예) 2026-11-27 09:00");
            }
        }
    }

    public static LocalDate readDate(String prompt, boolean optional) {
        while (true) {
            String s = readLine(prompt + " [yyyy-MM-dd]: ");
            if (s.isEmpty() && optional) return null;
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                println("  날짜 형식이 올바르지 않습니다. 예) 2026-11-27");
            }
        }
    }

    public static LocalTime readTime(String prompt) {
        while (true) {
            String s = readLine(prompt + " [HH:mm]: ");
            try {
                return LocalTime.parse(s);
            } catch (DateTimeParseException e) {
                println("  시각 형식이 올바르지 않습니다. 예) 09:00");
            }
        }
    }

    /** 번호가 붙은 목록에서 하나를 고른다. 0은 취소(null). */
    public static <T> T choose(String title, List<T> items) {
        if (items.isEmpty()) {
            println("  선택할 항목이 없습니다.");
            return null;
        }
        println(title);
        for (int i = 0; i < items.size(); i++) println(String.format("  %d) %s", i + 1, items.get(i)));
        int n = readInt("  번호 (0=취소): ", 0, items.size());
        return n == 0 ? null : items.get(n - 1);
    }

    public static <E extends Enum<E>> E chooseEnum(String title, E[] values) {
        return choose(title, List.of(values));
    }

    public static void pause() { readLine("\n(Enter를 누르면 계속)"); }
}
