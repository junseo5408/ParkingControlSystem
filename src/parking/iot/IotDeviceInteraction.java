package parking.iot;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.enumeration.RepairRequestStatus;

/**
 * «user interaction» IoT 장치 등록·관리, 수리 요청 화면.
 * (클래스 다이어그램에 추가가 필요한 경계 클래스)
 */
public class IotDeviceInteraction extends ConsoleInteraction {
    private final IotDeviceControl control;

    public IotDeviceInteraction(IotDeviceControl control) { this.control = control; }

    @Override
    public void open() {
        while (true) {
            title("IoT 장치 및 시설 관리");
            ConsoleIO.println("  1) 장치 목록     2) 장치 등록     3) 설치 위치 변경");
            ConsoleIO.println("  4) 수리 요청 등록 5) 수리 요청 목록 6) 수리 요청 상태 변경   0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 6)) {
                case 1 -> exec(control::devices).ifPresent(l -> { l.forEach(d -> ConsoleIO.println("  " + d)); ConsoleIO.pause(); });
                case 2 -> register();
                case 3 -> changeLocation();
                case 4 -> registerRepair();
                case 5 -> exec(control::repairRequests).ifPresent(l -> {
                    if (l.isEmpty()) ConsoleIO.println("  수리 요청이 없습니다.");
                    l.forEach(r -> ConsoleIO.println("  " + r));
                    ConsoleIO.pause();
                });
                case 6 -> updateRepair();
                default -> { return; }
            }
        }
    }

    private void register() {
        String type = ConsoleIO.choose("장치 유형:", IotDeviceControl.DEVICE_TYPES);
        if (type == null) return;
        String id = ConsoleIO.readRequired("장치 식별번호 (예 CAM-G3): ");
        String target = ConsoleIO.readRequired(type.equals("주차면센서") ? "연결 주차면 ID (예 A-01): " : "연결 게이트 ID (예 G1): ");
        String loc = ConsoleIO.readLine("설치 위치: ");
        if (!ConsoleIO.confirm("등록할까요?")) return;                                             // 취소 시 기존 정보 유지
        exec(() -> control.register(type, id, loc, target)).ifPresent(d -> ConsoleIO.println("  등록 완료: " + d));
    }

    private void changeLocation() {
        exec(control::devices).ifPresent(l -> {
            IotDevice d = ConsoleIO.choose("장치 선택:", l);
            if (d == null) return;
            String loc = ConsoleIO.readRequired("새 설치 위치: ");
            if (execVoid(() -> control.changeLocation(d.getDeviceId(), loc))) ConsoleIO.println("  변경 완료");
        });
    }

    private void registerRepair() {
        String type = ConsoleIO.readLine("시설물 종류: ");
        String loc = ConsoleIO.readLine("고장 위치: ");
        String summary = ConsoleIO.readLine("고장 내용: ");
        String desc = ConsoleIO.readLine("상세 설명: ");
        exec(() -> control.registerRepair(type, loc, summary, desc)).ifPresent(r -> ConsoleIO.println("  등록 완료: " + r));
    }

    private void updateRepair() {
        exec(control::repairRequests).ifPresent(l -> {
            RepairRequest r = ConsoleIO.choose("수리 요청 선택:", l);
            if (r == null) return;
            RepairRequestStatus s = ConsoleIO.chooseEnum("새 상태:", RepairRequestStatus.values());
            if (s != null && execVoid(() -> r.setStatus(s))) ConsoleIO.println("  변경 완료");
        });
    }
}
