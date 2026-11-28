package parking.iot;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import parking.common.Core;
import parking.common.EventLog;

/**
 * 장치 통신 담당 (구현 보조 클래스, 분석 클래스 다이어그램에는 없음).
 * 시뮬레이터(현장 장치 역할)와 TCP 소켓 하나로 연결되고, 받은 메시지를 장치 종류별 처리기로 넘긴다.
 * 모든 장치 클래스는 이 클래스를 통해서만 메시지를 보내므로, 나중에 MQTT로 바꿀 때 이 클래스만 고치면 된다.
 */
public class DeviceGateway {
    private final Map<String, Consumer<DeviceMessage>> handlers = new HashMap<>();
    private Consumer<Boolean> connectionListener = c -> { };
    private volatile PrintWriter out;

    public void onMessage(String deviceType, Consumer<DeviceMessage> handler) {
        handlers.put(deviceType, handler);
    }

    public void onConnectionChanged(Consumer<Boolean> listener) { this.connectionListener = listener; }

    public boolean isConnected() { return out != null; }

    /** 서버 소켓을 열고 시뮬레이터 접속을 기다린다 (별도 스레드). */
    public void start(int port) throws IOException {
        ServerSocket server = new ServerSocket(port, 50, java.net.InetAddress.getLoopbackAddress()); // 이 PC 안에서만 접속 (방화벽 경고 방지)
        Thread t = new Thread(() -> acceptLoop(server), "gateway-accept");
        t.setDaemon(true);
        t.start();
    }

    private void acceptLoop(ServerSocket server) {
        while (true) {
            try (Socket s = server.accept();
                 BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
                out = new PrintWriter(s.getOutputStream(), true, StandardCharsets.UTF_8);
                Core.submit(() -> {
                    EventLog.log("NET", "시뮬레이터 연결됨");
                    connectionListener.accept(true);
                });
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.isBlank()) continue;
                    String received = line;
                    Core.submit(() -> dispatch(received));
                }
            } catch (IOException e) {
                // 연결이 끊김 → 아래에서 처리
            }
            out = null;
            Core.submit(() -> {
                EventLog.log("NET", "시뮬레이터 연결 끊김");
                connectionListener.accept(false);
            });
        }
    }

    private void dispatch(String line) {
        EventLog.log("RX", line);
        DeviceMessage msg = DeviceMessage.parse(line);
        Consumer<DeviceMessage> h = handlers.get(msg.type());
        if (h == null) {
            EventLog.log("NET", "알 수 없는 메시지 무시: " + line);
            return;
        }
        h.accept(msg);
    }

    /** 운전자 키오스크 화면에 안내 문구 표시. */
    public void showOnKiosk(String gateId, String text) {
        send(DeviceMessage.format("KIOSK", gateId, "SHOW", text));
    }

    /** 장치로 명령 전송. 연결이 없으면 false (장치 응답 없음으로 처리). */
    public boolean send(String line) {
        PrintWriter w = out;
        if (w == null) {
            EventLog.log("TX", "(전송 실패, 연결 없음) " + line);
            return false;
        }
        w.println(line);
        EventLog.log("TX", line);
        return true;
    }
}
