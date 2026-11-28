package parking.simulator;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import parking.common.ConsoleIO;

/**
 * 현장 장치 + 운전자 시뮬레이터 (별도 창에서 실행).
 * 사람이 명령을 입력하면 카메라·센서·키오스크가 보낸 것처럼 주차장 시스템에 메시지를 보내고,
 * 시스템이 보낸 차단기·전광판·키오스크 명령을 화면에 출력한다. 차단기 명령에는 자동으로 응답(ACK)한다.
 */
public class SimulatorApp {
    private static final String HELP = """
            ┌─ 시뮬레이터 명령 ────────────────────────────────────────────────┐
            │ enter <차량번호> [신뢰도]   입구 카메라가 번호판 인식 (예: enter 12가3456) │
            │ exit <차량번호> [신뢰도]    출구 카메라가 번호판 인식                      │
            │ unreadable [in|out]        번호판을 읽지 못함 (재촬영 흐름)               │
            │ manual <차량번호> [in|out]  키오스크에서 차량번호 직접 입력               │
            │ pass [in|out]              차량이 차단기를 통과함                         │
            │ park <주차면> / leave <주차면>  주차면 센서 점유/해제 (예: park A-01)    │
            │ spaces                     운전자: 잔여 주차면 조회                       │
            │ fee <차량번호>             운전자: 요금 조회                              │
            │ pay <차량번호> [fail|pending]  운전자: 요금 결제 (fail=결제 실패)        │
            │ fail <장치ID> [설명] / recover <장치ID>   장치 고장/복구 (예: fail BAR-G1)│
            │ time +2h | +30m | +45s     시뮬레이션 시간 진행                          │
            │ status    고장 낸 장치 목록      help    도움말      quit    종료         │
            └──────────────────────────────────────────────────────────────────┘""";

    private PrintWriter out;
    private final Set<String> failedDevices = new TreeSet<>();
    private final Map<String, String[]> lastRead = new HashMap<>();      // 게이트별 마지막 촬영 (재촬영용)

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5050;
        new SimulatorApp().run(port);
    }

    private void run(int port) throws InterruptedException {
        Socket socket = connect(port);
        if (socket == null) return;
        Thread reader = new Thread(() -> readLoop(socket), "sim-reader");
        reader.setDaemon(true);
        reader.start();
        ConsoleIO.println(HELP);
        while (true) {
            String line = ConsoleIO.readLine("sim> ");
            if (line.equalsIgnoreCase("quit")) break;
            if (!line.isBlank()) handle(line.trim().split("\\s+"));
        }
        try { socket.close(); } catch (IOException ignored) { }
    }

    private Socket connect(int port) throws InterruptedException {
        for (int i = 0; i < 20; i++) {
            try {
                Socket s = new Socket("localhost", port);
                out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8);
                ConsoleIO.println("[시뮬레이터] 주차장 시스템에 연결되었습니다 (localhost:" + port + ")");
                return s;
            } catch (IOException e) {
                Thread.sleep(500);
            }
        }
        ConsoleIO.println("[시뮬레이터] 주차장 시스템에 연결할 수 없습니다. 시스템을 먼저 실행하세요.");
        return null;
    }

    // ── 사람이 입력한 명령 → 장치 메시지 ──
    private void handle(String[] c) {
        String cmd = c[0].toLowerCase();
        switch (cmd) {
            case "enter", "exit" -> {
                if (c.length < 2) { say("사용법: " + cmd + " <차량번호> [신뢰도]"); return; }
                camera(cmd.equals("enter") ? "G1" : "G2", c[1], c.length > 2 ? c[2] : "0.95");
            }
            case "unreadable" -> camera(gate(c, 1), "?", "0.0");
            case "manual" -> {
                if (c.length < 2) { say("사용법: manual <차량번호> [in|out]"); return; }
                send("KIOSK " + gate(c, 2) + " MANUAL " + c[1]);
            }
            case "pass" -> {
                String g = gate(c, 1);
                if (failedDevices.contains("VS-" + g)) say("[" + g + " 통과감지기] 고장 상태라 신호를 보내지 못했습니다.");
                else send("VSENSOR " + g + " PASSED");
            }
            case "park", "leave" -> {
                if (c.length < 2) { say("사용법: " + cmd + " <주차면ID>"); return; }
                if (failedDevices.contains("PS-" + c[1])) { say("[" + c[1] + " 센서] 고장 상태입니다."); return; }
                send("SPACE " + c[1] + (cmd.equals("park") ? " OCCUPIED" : " VACANT"));
            }
            case "spaces" -> send("KIOSK G1 SPACES");
            case "fee" -> {
                if (c.length < 2) { say("사용법: fee <차량번호>"); return; }
                send("KIOSK G2 QUOTE " + c[1]);
            }
            case "pay" -> {
                if (c.length < 2) { say("사용법: pay <차량번호> [fail|pending]"); return; }
                send("KIOSK G2 PAY " + c[1] + " " + (c.length > 2 ? c[2] : "card"));
            }
            case "fail", "recover" -> {
                if (c.length < 2) { say("사용법: " + cmd + " <장치ID>"); return; }
                String id = c[1].toUpperCase();
                if (cmd.equals("fail")) failedDevices.add(id); else failedDevices.remove(id);
                String desc = c.length > 2 ? " " + String.join(" ", java.util.Arrays.copyOfRange(c, 2, c.length)) : "";
                send("DEVICE " + id + (cmd.equals("fail") ? " FAULT" + desc : " RECOVER"));
            }
            case "time" -> {
                long sec = parseDuration(c.length > 1 ? c[1] : "");
                if (sec <= 0) { say("사용법: time +2h | +30m | +45s"); return; }
                send("TIME SIM ADVANCE " + sec);
            }
            case "status" -> say("고장 상태 장치: " + (failedDevices.isEmpty() ? "없음" : failedDevices));
            case "help" -> say(HELP);
            default -> say("알 수 없는 명령입니다. help 를 입력하세요.");
        }
    }

    private void camera(String gate, String plate, String conf) {
        if (failedDevices.contains("CAM-" + gate)) {               // 카메라 고장 → 이미지 없음 (E1)
            send("CAMERA " + gate + " NOIMAGE");
            return;
        }
        lastRead.put(gate, new String[]{plate, conf});
        send("CAMERA " + gate + " READ " + plate + " " + conf);
    }

    // ── 시스템이 보낸 명령 → 화면 출력 + 장치 응답 ──
    private void readLoop(Socket socket) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) onSystemMessage(line);
        } catch (IOException ignored) { }
        say("[시뮬레이터] 주차장 시스템과 연결이 끊겼습니다.");
    }

    private void onSystemMessage(String line) {
        String[] p = line.split(" ", 4);
        if (p.length < 3) return;
        String type = p[0], gate = p[1], action = p[2], rest = p.length > 3 ? p[3] : "";
        switch (type) {
            case "BARRIER" -> {
                say("[" + gate + " 차단기] " + (action.equals("OPEN") ? "Open door" : "Close door"));
                if (failedDevices.contains("BAR-" + gate)) send("BARRIER " + gate + " ERROR 모터 이상");
                else send("BARRIER " + gate + " ACK " + action);
            }
            case "DISPLAY" -> say("[" + gate + " 전광판] " + rest);
            case "KIOSK" -> say("[키오스크] " + rest.replace(" | ", "\n           "));
            case "CAMERA" -> {
                if (action.equals("RECAPTURE")) {
                    say("[" + gate + " 카메라] 재촬영");
                    String[] last = lastRead.get(gate);
                    if (last != null) camera(gate, last[0], last[1]);
                }
            }
            default -> say("[시스템] " + line);
        }
    }

    private static String gate(String[] c, int idx) {
        return c.length > idx && c[idx].equalsIgnoreCase("out") ? "G2" : "G1";
    }

    private static long parseDuration(String s) {
        try {
            String v = s.replace("+", "").toLowerCase();
            long n = Long.parseLong(v.substring(0, v.length() - 1));
            return switch (v.charAt(v.length() - 1)) {
                case 'h' -> n * 3600;
                case 'm' -> n * 60;
                case 's' -> n;
                default -> -1;
            };
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private void send(String msg) { out.println(msg); }

    private synchronized void say(String s) {
        ConsoleIO.OUT.println("\r" + s);
        ConsoleIO.OUT.print("sim> ");
        ConsoleIO.OUT.flush();
    }
}
