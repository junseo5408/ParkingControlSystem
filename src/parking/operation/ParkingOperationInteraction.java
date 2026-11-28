package parking.operation;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Supplier;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.common.SimClock;
import parking.enumeration.ViolationType;
import parking.history.HistoryService;
import parking.space.ParkingLot;

/**
 * «user interaction» 관리자 로그인, 운영 시간·임시 휴장, 주차 위반 등록, 장기 주차 조회 화면.
 * (클래스 다이어그램에 추가가 필요한 경계 클래스)
 */
public class ParkingOperationInteraction extends ConsoleInteraction {
    private final AuthenticationService auth;
    private final ParkingLot lot;
    private final HistoryService history;
    private final Supplier<AdminAccount> currentAdmin;

    public ParkingOperationInteraction(AuthenticationService auth, ParkingLot lot, HistoryService history,
                                       Supplier<AdminAccount> currentAdmin) {
        this.auth = auth;
        this.lot = lot;
        this.history = history;
        this.currentAdmin = currentAdmin;
    }

    /** 관리자 로그인 화면 (유스케이스 6.1). 성공하면 세션 반환, 종료를 고르면 null. */
    public AdminSession login() {
        while (true) {
            title("관리자 로그인  (종료하려면 아이디에 exit)");
            String id = ConsoleIO.readLine("아이디: ");
            if (id.equalsIgnoreCase("exit")) return null;
            String pw = ConsoleIO.readPassword("비밀번호: ");
            var s = exec(() -> auth.login(id, pw));
            if (s.isPresent()) return s.get();
        }
    }

    @Override
    public void open() {
        while (true) {
            title("운영 관리");
            ConsoleIO.println("  1) 운영 시간·휴장 조회   2) 요일별 운영 시간 변경   3) 임시 휴장 등록   4) 임시 휴장 삭제");
            ConsoleIO.println("  5) 주차 위반 내역 등록   6) 위반 내역 목록");
            ConsoleIO.println("  7) 장기 주차 차량 조회   8) 장기 주차 기준 변경   0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 8)) {
                case 1 -> exec(() -> List.of(lot.getOperatingHours(), lot.getClosures())).ifPresent(l -> {
                    ConsoleIO.println("  [요일별 운영 시간]");
                    lot.getOperatingHours().forEach(h -> ConsoleIO.println("  " + h));
                    ConsoleIO.println("  [임시 휴장]");
                    if (lot.getClosures().isEmpty()) ConsoleIO.println("  없음");
                    lot.getClosures().forEach(c -> ConsoleIO.println("  " + c));
                    ConsoleIO.pause();
                });
                case 2 -> {
                    DayOfWeek day = ConsoleIO.chooseEnum("요일:", DayOfWeek.values());
                    if (day == null) continue;
                    LocalTime open = ConsoleIO.readTime("시작 시각 (00:00~00:00 = 24시간)");
                    LocalTime close = ConsoleIO.readTime("종료 시각");
                    if (execVoid(() -> lot.setOperatingHours(day, open, close))) ConsoleIO.println("  변경 완료 (신규 입차 승인에 바로 반영)");
                }
                case 3 -> {
                    LocalDateTime s = ConsoleIO.readDateTime("휴장 시작", false);
                    LocalDateTime e = ConsoleIO.readDateTime("휴장 종료", false);
                    String reason = ConsoleIO.readLine("사유: ");
                    exec(() -> lot.addClosure(s, e, reason)).ifPresent(c -> ConsoleIO.println("  등록 완료: " + c));
                }
                case 4 -> exec(() -> List.copyOf(lot.getClosures())).ifPresent(l -> {
                    TemporaryClosure c = ConsoleIO.choose("삭제할 휴장 일정:", l);
                    if (c != null && execVoid(() -> lot.removeClosure(c))) ConsoleIO.println("  삭제 완료");
                });
                case 5 -> registerViolation();
                case 6 -> exec(history::violations).ifPresent(l -> {
                    if (l.isEmpty()) ConsoleIO.println("  위반 내역이 없습니다.");
                    l.forEach(v -> ConsoleIO.println("  " + v));
                    ConsoleIO.pause();
                });
                case 7 -> longStay();
                case 8 -> {
                    int m = ConsoleIO.readInt("장기 주차 기준(분): ", 1, 100000);
                    if (execVoid(() -> lot.setLongStayThresholdMinutes(m))) ConsoleIO.println("  변경 완료");
                }
                default -> { return; }
            }
        }
    }

    private void registerViolation() {
        String plate = ConsoleIO.readLine("차량번호: ");
        ViolationType type = ConsoleIO.chooseEnum("위반 유형:", ViolationType.values());
        String loc = ConsoleIO.readLine("발생 위치: ");
        LocalDateTime at = ConsoleIO.readDateTime("발생 시각 (빈 값=지금)", true);
        LocalDateTime when = at == null ? SimClock.now() : at;
        String desc = ConsoleIO.readLine("상세 내용: ");
        exec(() -> history.registerViolation(plate, type, loc, when, desc, currentAdmin.get()))
                .ifPresent(v -> ConsoleIO.println("  등록 완료: " + v));
    }

    private void longStay() {
        exec(() -> {
            if (history.activeCount() == 0) return null;                                     // 4a
            return history.findLongStay(SimClock.now());
        }).ifPresentOrElse(l -> {
            ConsoleIO.println("  기준: " + lot.getLongStayThresholdMinutes() + "분 초과");
            if (l.isEmpty()) ConsoleIO.println("  장기 주차 기준을 넘은 차량이 없습니다.");          // 5a
            l.forEach(s -> ConsoleIO.println("  " + s));
        }, () -> ConsoleIO.println("  현재 주차 중인 차량이 없습니다."));
        ConsoleIO.pause();
    }
}
