package parking.space;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.enumeration.ParkingSpaceType;

/**
 * «user interaction» 잔여 공간 조회, 주차 구역·주차면 관리 화면.
 * (클래스 다이어그램에 추가가 필요한 경계 클래스)
 */
public class ParkingSpaceInteraction extends ConsoleInteraction {
    private final ParkingAvailabilityService service;

    public ParkingSpaceInteraction(ParkingAvailabilityService service) { this.service = service; }

    @Override
    public void open() {
        while (true) {
            title("주차 공간 관리");
            ConsoleIO.println("  1) 주차 현황 조회   2) 구역 추가   3) 주차면 추가");
            ConsoleIO.println("  4) 전용 주차구역 지정/해제   5) 주차면 운영/이용 중지   6) 운영 정원 변경   0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 6)) {
                case 1 -> showStatus();
                case 2 -> {
                    String id = ConsoleIO.readRequired("구역 ID (예 C): ");
                    String name = ConsoleIO.readRequired("구역 이름: ");
                    String loc = ConsoleIO.readLine("위치: ");
                    exec(() -> service.addZone(id, name, loc)).ifPresent(z -> ConsoleIO.println("  추가 완료: " + z));
                }
                case 3 -> {
                    String zone = ConsoleIO.readRequired("구역 ID: ");
                    String id = ConsoleIO.readRequired("주차면 번호 (예 C-01): ");
                    String loc = ConsoleIO.readLine("위치: ");
                    exec(() -> service.addSpace(zone, id, loc, ParkingSpaceType.GENERAL)).ifPresent(s -> ConsoleIO.println("  추가 완료: " + s));
                }
                case 4 -> {
                    String id = ConsoleIO.readRequired("주차면 번호: ");
                    ParkingSpaceType t = ConsoleIO.chooseEnum("용도 (일반=해제):", ParkingSpaceType.values());
                    if (t == null) continue;
                    String group = t == ParkingSpaceType.GENERAL ? "" : ConsoleIO.readLine("이용 대상: ");
                    if (execVoid(() -> service.designate(id, t, group))) ConsoleIO.println("  지정 완료");
                }
                case 5 -> {
                    String id = ConsoleIO.readRequired("주차면 번호: ");
                    boolean on = ConsoleIO.confirm("운영 상태로 둘까요? (n=이용 중지)");
                    if (execVoid(() -> service.setInService(id, on))) ConsoleIO.println("  변경 완료");
                }
                case 6 -> {
                    int c = ConsoleIO.readInt("운영 정원: ", 1, 10000);
                    if (execVoid(() -> service.setCapacity(c))) ConsoleIO.println("  변경 완료");
                }
                default -> { return; }
            }
        }
    }

    private void showStatus() {
        exec(service::statusLines).ifPresent(l -> { l.forEach(ConsoleIO::println); ConsoleIO.pause(); });
    }

    /** 운전자 키오스크용 잔여 공간 안내 (시뮬레이터의 "spaces" 명령). */
    public String kioskText() {
        return String.join(" | ", service.statusLines());
    }
}
