package parking.iot;

import java.util.Arrays;
import java.util.List;

/**
 * 시뮬레이터와 주고받는 한 줄 메시지.
 * 형식: "장치종류 대상 동작 값..."  예) CAMERA G1 READ 12가3456 0.95 / BARRIER G1 ACK OPEN
 */
public record DeviceMessage(String type, String target, String action, List<String> args) {

    public static DeviceMessage parse(String line) {
        String[] p = line.trim().split("\\s+");
        String type = p.length > 0 ? p[0].toUpperCase() : "";
        String target = p.length > 1 ? p[1] : "";
        String action = p.length > 2 ? p[2].toUpperCase() : "";
        List<String> args = p.length > 3 ? Arrays.asList(Arrays.copyOfRange(p, 3, p.length)) : List.of();
        return new DeviceMessage(type, target, action, args);
    }

    public String arg(int i, String fallback) { return i < args.size() ? args.get(i) : fallback; }

    public static String format(String type, String target, String action, Object... args) {
        StringBuilder sb = new StringBuilder(type).append(' ').append(target).append(' ').append(action);
        for (Object a : args) sb.append(' ').append(a);
        return sb.toString();
    }
}
