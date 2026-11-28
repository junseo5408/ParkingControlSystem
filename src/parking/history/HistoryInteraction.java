package parking.history;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

import parking.access.ParkingSession;
import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.enumeration.ParkingSessionStatus;
import parking.operation.AdminAccount;

/**
 * «user interaction» 입·출차 이력 조회, 기록 오류 정정, 운영 통계 화면.
 * (클래스 다이어그램에 추가가 필요한 경계 클래스)
 */
public class HistoryInteraction extends ConsoleInteraction {
    private final HistoryService service;
    private final Supplier<AdminAccount> currentAdmin;

    public HistoryInteraction(HistoryService service, Supplier<AdminAccount> currentAdmin) {
        this.service = service;
        this.currentAdmin = currentAdmin;
    }

    @Override
    public void open() {
        while (true) {
            title("이력 및 통계");
            ConsoleIO.println("  1) 입·출차 이력 조회   2) 기록 오류 정정   3) 정정 이력");
            ConsoleIO.println("  4) 운영 통계 및 보고서 생성   0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 4)) {
                case 1 -> search().ifPresent(l -> ConsoleIO.pause());
                case 2 -> correct();
                case 3 -> exec(service::corrections).ifPresent(l -> {
                    if (l.isEmpty()) ConsoleIO.println("  정정 이력이 없습니다.");
                    l.forEach(c -> ConsoleIO.println("  " + c));
                    ConsoleIO.pause();
                });
                case 4 -> report();
                default -> { return; }
            }
        }
    }

    private java.util.Optional<List<ParkingSession>> search() {
        String plate = ConsoleIO.readLine("차량번호 (일부 가능, 빈 값=전체): ");
        LocalDateTime from = ConsoleIO.readDateTime("조회 시작 (빈 값=제한 없음)", true);
        LocalDateTime to = ConsoleIO.readDateTime("조회 종료 (빈 값=제한 없음)", true);
        ParkingSessionStatus st = ConsoleIO.confirm("이용 상태로 거를까요?")
                ? ConsoleIO.chooseEnum("상태:", ParkingSessionStatus.values()) : null;
        var result = exec(() -> service.search(plate, from, to, st));
        result.ifPresent(l -> {
            if (l.isEmpty()) ConsoleIO.println("  조회 결과가 없습니다.");                       // 5a
            l.forEach(s -> ConsoleIO.println("  " + s));
        });
        return result;
    }

    private void correct() {
        search().ifPresent(list -> {
            ParkingSession s = ConsoleIO.choose("정정할 기록:", list);
            if (s == null) return;
            String field = ConsoleIO.choose("정정할 항목:", HistoryService.CORRECTABLE_FIELDS);
            if (field == null) return;
            String value = ConsoleIO.readLine("새 값" + (field.equals("차량번호") ? "" : " [yyyy-MM-dd HH:mm]") + ": ");
            String reason = ConsoleIO.readLine("정정 사유: ");
            exec(() -> service.correct(s, field, value, reason, currentAdmin.get()))
                    .ifPresent(h -> ConsoleIO.println("  정정 완료: " + h));
        });
    }

    private void report() {
        LocalDateTime from = ConsoleIO.readDateTime("기간 시작", false);
        LocalDateTime to = ConsoleIO.readDateTime("기간 종료", false);
        exec(() -> service.generateReport(from, to)).ifPresent(r -> {
            ConsoleIO.println("\n" + r.toText());
            if (ConsoleIO.confirm("\n보고서 파일로 저장할까요?"))
                exec(() -> service.writeReportFile(r)).ifPresent(p -> ConsoleIO.println("  저장 완료: " + p));
        });
    }
}
