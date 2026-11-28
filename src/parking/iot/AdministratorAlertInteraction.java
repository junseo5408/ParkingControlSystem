package parking.iot;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;

/** «user interaction» 관리자 알림 확인 화면. */
public class AdministratorAlertInteraction extends ConsoleInteraction {
    private final IotDeviceControl control;

    public AdministratorAlertInteraction(IotDeviceControl control) { this.control = control; }

    @Override
    public void open() {
        title("알림 확인");
        exec(() -> {
            var alerts = control.alerts();
            alerts.forEach(a -> a.markRead());          // 확인한 알림은 읽음 처리
            return alerts;
        }).ifPresent(alerts -> {
            if (alerts.isEmpty()) ConsoleIO.println("  알림이 없습니다.");
            for (int i = alerts.size() - 1; i >= 0; i--) ConsoleIO.println("  " + alerts.get(i));
        });
        exec(control::openFaults).ifPresent(faults -> {
            ConsoleIO.println("\n  [복구되지 않은 장치 고장]");
            if (faults.isEmpty()) ConsoleIO.println("  없음");
            faults.forEach(f -> ConsoleIO.println("  " + f));
        });
        ConsoleIO.pause();
    }
}
