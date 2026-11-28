package parking.fee;

import java.time.LocalDateTime;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.common.SimClock;

/** «user interaction» 관리자 요금 정책 화면. */
public class ParkingFeePolicyInteraction extends ConsoleInteraction {
    private final ParkingFeeCalculator calculator;

    public ParkingFeePolicyInteraction(ParkingFeeCalculator calculator) { this.calculator = calculator; }

    @Override
    public void open() {
        while (true) {
            title("주차 요금 정책 관리");
            exec(() -> calculator.policyAt(SimClock.now())).ifPresent(p -> ConsoleIO.println("  현재 적용: " + p));
            ConsoleIO.println("  1) 정책 목록   2) 새 정책 등록 (변경)   0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 2)) {
                case 1 -> exec(calculator::policies).ifPresent(l -> { l.forEach(p -> ConsoleIO.println("  " + p)); ConsoleIO.pause(); });
                case 2 -> register();
                default -> { return; }
            }
        }
    }

    private void register() {
        int base = ConsoleIO.readInt("기본요금(원): ", -1_000_000, 1_000_000);
        int unit = ConsoleIO.readInt("과금 단위(분): ", -1000, 1440);
        int hourly = ConsoleIO.readInt("시간당 추가요금(원): ", -1_000_000, 1_000_000);
        int free = ConsoleIO.readInt("무료 주차 시간(분): ", -1000, 1440);
        int max = ConsoleIO.readInt("하루 최대 요금(원): ", -1_000_000, 10_000_000);
        String discount = ConsoleIO.readLine("할인 조건 (예 LIGHT:50,EV:30, 빈 값=없음): ");
        LocalDateTime from = ConsoleIO.readDateTime("적용 시작 시각 (빈 값=지금)", true);
        LocalDateTime start = from == null ? SimClock.now() : from;
        exec(() -> calculator.addPolicy(base, hourly, free, unit, discount, max, start))
                .ifPresent(p -> ConsoleIO.println("  등록 완료: " + p));
    }
}
