package parking.access;

import java.util.function.Supplier;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.enumeration.BarrierCommand;
import parking.infra.DataStore;
import parking.operation.AdminAccount;

/** «user interaction» 차단기 원격 제어 화면 (유스케이스 2.4). */
public class BarrierControlInteraction extends ConsoleInteraction {
    private final GateControl gateControl;
    private final DataStore store;
    private final Supplier<AdminAccount> currentAdmin;

    public BarrierControlInteraction(GateControl gateControl, DataStore store, Supplier<AdminAccount> currentAdmin) {
        this.gateControl = gateControl;
        this.store = store;
        this.currentAdmin = currentAdmin;
    }

    @Override
    public void open() {
        while (true) {
            title("차단기 원격 제어");
            ConsoleIO.println("  1) 차단기 제어   2) 제어 이력   0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 2)) {
                case 1 -> control();
                case 2 -> exec(() -> java.util.List.copyOf(store.barrierRecords)).ifPresent(l -> {
                    if (l.isEmpty()) ConsoleIO.println("  제어 이력이 없습니다.");
                    l.forEach(r -> ConsoleIO.println("  " + r));
                    ConsoleIO.pause();
                });
                default -> { return; }
            }
        }
    }

    private void control() {
        exec(gateControl::barrierControls).ifPresent(list -> {
            BarrierControl bc = ConsoleIO.choose("제어할 차단기:", list);                // 1~3단계
            if (bc == null) return;
            BarrierCommand cmd = ConsoleIO.chooseEnum("명령:", BarrierCommand.values());   // 4~5단계
            if (cmd == null) return;
            String reason = ConsoleIO.readRequired("사유 (예: 카메라 장애, 화재 대피): ");
            if (!ConsoleIO.confirm(bc.getGate() + " 차단기에 '" + cmd + "' 명령을 보낼까요?")) return; // 6a 취소
            exec(() -> bc.remoteCommand(currentAdmin.get(), cmd, reason))
                    .ifPresent(r -> ConsoleIO.println("  전송 완료: " + r + "\n  (장치 응답 결과는 제어 이력에서 확인)"));
        });
    }
}
