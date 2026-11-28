package parking.app;

import parking.common.ConsoleIO;
import parking.common.Core;
import parking.common.SimClock;
import parking.operation.AdminSession;

/** 관리자 프로그램 메인 메뉴 (액터: 관리자). 각 메뉴는 패키지별 Interaction 클래스로 넘어간다. */
public class AdminConsole {
    private final ParkingSystem sys;

    public AdminConsole(ParkingSystem sys) { this.sys = sys; }

    public void run() {
        while (true) {
            AdminSession session = sys.operationUi.login();
            if (session == null) return;
            Core.run(() -> sys.adminSession = session);
            boolean exit = mainMenu();
            Core.run(() -> sys.auth.logout(session));
            if (exit) return;
        }
    }

    /** @return 프로그램 종료를 골랐으면 true, 로그아웃이면 false */
    private boolean mainMenu() {
        while (true) {
            printHeader();
            ConsoleIO.println("  1) 차량·출입 권한 관리     2) 차단기 원격 제어");
            ConsoleIO.println("  3) 주차 요금 정책 관리     4) 주차 공간 관리");
            ConsoleIO.println("  5) IoT 장치·시설 관리      6) 알림 확인");
            ConsoleIO.println("  7) 운영 관리 (운영 시간, 위반, 장기 주차)");
            ConsoleIO.println("  8) 이력 및 통계            9) 로그아웃    0) 프로그램 종료");
            switch (ConsoleIO.readInt("선택: ", 0, 9)) {
                case 1 -> sys.vehicleUi.open();
                case 2 -> sys.barrierUi.open();
                case 3 -> sys.feePolicyUi.open();
                case 4 -> sys.spaceUi.open();
                case 5 -> sys.deviceUi.open();
                case 6 -> sys.alertUi.open();
                case 7 -> sys.operationUi.open();
                case 8 -> sys.historyUi.open();
                case 9 -> { return false; }
                default -> { return true; }
            }
        }
    }

    private void printHeader() {
        String info = Core.call(() -> String.format("시각 %s | 남은 주차면 %d/%d | 현장 장치 %s | 읽지 않은 알림 %d건",
                SimClock.nowText(), sys.availability.getAvailableCount(), sys.lot.getOperatingCapacity(),
                sys.gateway.isConnected() ? "연결됨" : "연결 안 됨", sys.iot.unreadAlertCount()));
        ConsoleIO.println("\n========== 스마트 주차장 관리자 (" + sys.currentAdminName() + ") ==========");
        ConsoleIO.println("  " + info);
    }
}
