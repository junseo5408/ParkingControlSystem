package parking.app;

import java.io.IOException;
import java.util.List;

import parking.common.ConsoleIO;
import parking.common.Core;
import parking.common.EventLog;

/**
 * 주차장 시스템 실행 진입점 (관리자 프로그램).
 * 1) 업무 객체 생성  2) 장치 통신 서버 시작  3) 시뮬레이터 창과 실시간 로그 창 띄우기  4) 관리자 메뉴
 *
 * IntelliJ 등에서 이 클래스를 그냥 실행하면 (Windows):
 *   관리자 창을 새 콘솔 창으로 다시 띄우고, 그 창이 시뮬레이터 창과 로그 창을 연다 → 창 3개
 *
 * 실행 옵션
 *   --in-window : 이미 콘솔 창 안에서 실행 중 (run.bat, 또는 위의 재실행) → 이 창을 관리자 창으로 사용
 *   --no-launch : 창을 하나도 띄우지 않음 (시뮬레이터를 직접 따로 실행할 때)
 */
public class ParkingSystemApp {
    public static final int PORT = 5050;

    public static void main(String[] args) throws IOException {
        List<String> opts = List.of(args);
        boolean noLaunch = opts.contains("--no-launch");

        // IDE에서 실행한 경우: 관리자 메뉴를 IDE 콘솔 대신 별도 창으로 다시 실행하고 이 프로세스는 끝낸다
        if (!noLaunch && !opts.contains("--in-window") && WindowLauncher.isWindows()) {
            if (WindowLauncher.relaunchAdminWindow()) {
                System.out.println("관리자 창을 새 콘솔 창으로 열었습니다. (시뮬레이터 창, 로그 창도 함께 열립니다)");
                try { Thread.sleep(3000); } catch (InterruptedException ignored) { }   // 새 창이 클래스 경로를 읽을 시간
                return;
            }
            System.out.println("새 창 실행에 실패해서 이 콘솔에서 계속합니다.");
        }

        EventLog.init();
        ParkingSystem sys = Core.call(ParkingSystem::new);
        sys.gateway.start(PORT);
        EventLog.log("SYS", "주차장 시스템 시작 (장치 통신 포트 " + PORT + ")");

        if (!noLaunch) WindowLauncher.launch(PORT);

        ConsoleIO.println("관리자 계정: admin / admin1234");
        new AdminConsole(sys).run();
        EventLog.log("SYS", "주차장 시스템 종료");
        System.exit(0);
    }
}
