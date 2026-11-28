package parking.vehicle;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

import parking.common.ConsoleIO;
import parking.common.ConsoleInteraction;
import parking.common.SimClock;
import parking.enumeration.AccessPermissionType;

/** «user interaction» 차량 등록, 정기 권한, 방문 임시 승인, 출입 제한 화면. */
public class VehicleManagementInteraction extends ConsoleInteraction {
    private final VehicleAccessService service;

    public VehicleManagementInteraction(VehicleAccessService service) { this.service = service; }

    @Override
    public void open() {
        while (true) {
            title("차량 및 출입 권한 관리");
            ConsoleIO.println("  1) 차량 등록          2) 차량 목록");
            ConsoleIO.println("  3) 정기 이용 권한 등록  4) 방문 차량 임시 출입 승인");
            ConsoleIO.println("  5) 출입 제한 차량 등록  6) 권한 해제/중지");
            ConsoleIO.println("  7) 권한 목록          0) 돌아가기");
            switch (ConsoleIO.readInt("선택: ", 0, 7)) {
                case 1 -> registerVehicle();
                case 2 -> exec(service::vehicles).ifPresent(l -> { l.forEach(v -> ConsoleIO.println("  " + v)); ConsoleIO.pause(); });
                case 3 -> grantRegular();
                case 4 -> approveTemporary();
                case 5 -> restrict();
                case 6 -> release();
                case 7 -> listPermissions();
                default -> { return; }
            }
        }
    }

    private void registerVehicle() {
        String number = ConsoleIO.readRequired("차량번호: ");
        String user = ConsoleIO.readRequired("이용자 식별 정보: ");
        boolean light = ConsoleIO.confirm("경차입니까?");
        boolean ev = ConsoleIO.confirm("전기차입니까?");
        exec(() -> service.registerVehicle(number, user, light, ev)).ifPresent(v -> ConsoleIO.println("  등록 완료: " + v));
    }

    private void grantRegular() {
        String number = ConsoleIO.readRequired("차량번호: ");
        LocalDateTime from = startOrNow();
        LocalDateTime until = ConsoleIO.readDateTime("종료 시각 (빈 값=기한 없음)", true);
        String cond = ConsoleIO.readLine("허용 시간 조건 (예 07:00-22:00, 빈 값=종일): ");
        Set<String> zones = new LinkedHashSet<>();
        String z = ConsoleIO.readLine("허용 구역 ID (쉼표 구분, 빈 값=전체): ");
        if (!z.isBlank()) for (String s : z.split(",")) zones.add(s.trim());
        exec(() -> service.grantRegular(number, from, until, cond, zones)).ifPresent(p -> ConsoleIO.println("  등록 완료: " + p));
    }

    private void approveTemporary() {
        String number = ConsoleIO.readRequired("방문 차량번호: ");
        String purpose = ConsoleIO.readRequired("방문 목적: ");
        LocalDateTime from = startOrNow();
        LocalDateTime until = ConsoleIO.readDateTime("출입 허용 종료 시각", false);
        exec(() -> service.approveTemporary(number, purpose, from, until)).ifPresent(p -> ConsoleIO.println("  승인 완료: " + p));
    }

    private void restrict() {
        String number = ConsoleIO.readRequired("제한할 차량번호: ");
        String reason = ConsoleIO.readLine("제한 사유: ");
        LocalDateTime from = startOrNow();
        LocalDateTime until = ConsoleIO.readDateTime("제한 종료 시각 (빈 값=무기한)", true);
        exec(() -> service.restrict(number, reason, from, until)).ifPresent(p -> ConsoleIO.println("  등록 완료: " + p));
    }

    private void release() {
        exec(() -> service.permissions(null, true)).ifPresent(list -> {
            AccessPermission p = ConsoleIO.choose("해제/중지할 권한:", list);
            if (p != null && ConsoleIO.confirm(p.getVehicleNumber() + " 의 " + p.getPermissionType() + " 권한을 해제할까요?"))
                if (execVoid(() -> service.release(p.getPermissionId()))) ConsoleIO.println("  처리 완료");
        });
    }

    private void listPermissions() {
        AccessPermissionType t = ConsoleIO.chooseEnum("권한 종류:", AccessPermissionType.values());
        exec(() -> service.permissions(t, false)).ifPresent(l -> {
            if (l.isEmpty()) ConsoleIO.println("  등록된 권한이 없습니다.");
            l.forEach(p -> ConsoleIO.println("  " + p));
            ConsoleIO.pause();
        });
    }

    private LocalDateTime startOrNow() {
        LocalDateTime t = ConsoleIO.readDateTime("시작 시각 (빈 값=지금 " + SimClock.nowText() + ")", true);
        return t == null ? SimClock.now() : t;
    }
}
