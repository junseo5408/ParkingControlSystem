package parking.vehicle;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import parking.access.LicensePlateRecognizer;
import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.common.SimClock;
import parking.enumeration.AccessPermissionStatus;
import parking.enumeration.AccessPermissionType;
import parking.infra.DataStore;

/**
 * «business logic» 차량 등록 검증, 출입 권한(정기/임시/제한)의 기간·중복 검증.
 * 유스케이스: 차량 등록, 정기 이용 권한 관리, 방문 차량 임시 출입 승인, 출입 제한 차량 등록/해제
 */
public class VehicleAccessService {
    private final DataStore store;

    public VehicleAccessService(DataStore store) { this.store = store; }

    // ── 차량 등록 ──
    public Vehicle registerVehicle(String number, String userId, boolean light, boolean ev) {
        if (!LicensePlateRecognizer.isValidFormat(number))
            throw new BusinessException("차량번호 형식이 올바르지 않습니다. 예) 12가3456");          // 2a
        if (findVehicle(number).isPresent())
            throw new BusinessException("이미 등록된 차량입니다. 기존 정보를 확인하세요.");            // 3a
        Vehicle v = new Vehicle(IdGenerator.next("V"), number, userId, light, ev);
        store.vehicles.add(v);
        EventLog.log("VEHICLE", "차량 등록 " + number);
        return v;
    }

    public Optional<Vehicle> findVehicle(String number) {
        return store.vehicles.stream().filter(v -> v.getVehicleNumber().equals(number)).findFirst();
    }

    public List<Vehicle> vehicles() { return List.copyOf(store.vehicles); }

    // ── 정기 이용 권한 ──
    public AccessPermission grantRegular(String number, LocalDateTime from, LocalDateTime until,
                                         String timeCondition, Set<String> zoneIds) {
        if (findVehicle(number).isEmpty())
            throw new BusinessException("등록되지 않은 차량입니다. 먼저 차량을 등록하세요.");          // 사전 조건
        validatePeriod(from, until);
        if (!AccessPermission.isValidTimeCondition(timeCondition))
            throw new BusinessException("시간 조건 형식은 HH:mm-HH:mm 입니다.");
        ensureNoOverlap(number, AccessPermissionType.REGULAR, from, until);
        AccessPermission p = add(number, AccessPermissionType.REGULAR, from, until, timeCondition, "");
        p.getAllowedZoneIds().addAll(zoneIds);
        return p;
    }

    // ── 방문 차량 임시 출입 ──
    public AccessPermission approveTemporary(String number, String purpose, LocalDateTime from, LocalDateTime until) {
        if (!LicensePlateRecognizer.isValidFormat(number))
            throw new BusinessException("차량번호 형식이 올바르지 않습니다.");
        if (until == null) throw new BusinessException("출입 허용 종료 시각을 입력하세요.");          // 5a
        validatePeriod(from, until);
        if (isRestricted(number, from))
            throw new BusinessException("출입 제한 대상 차량이라 임시 출입을 승인할 수 없습니다.");    // 6a
        ensureNoOverlap(number, AccessPermissionType.TEMPORARY, from, until);                     // 6b
        return add(number, AccessPermissionType.TEMPORARY, from, until, "", purpose);
    }

    // ── 출입 제한 ──
    public AccessPermission restrict(String number, String reason, LocalDateTime from, LocalDateTime until) {
        if (!LicensePlateRecognizer.isValidFormat(number))
            throw new BusinessException("차량번호 형식이 올바르지 않습니다.");
        if (reason == null || reason.isBlank()) throw new BusinessException("제한 사유를 입력하세요."); // 6a
        validatePeriod(from, until);
        ensureNoOverlap(number, AccessPermissionType.RESTRICTED, from, until);                    // 6b
        return add(number, AccessPermissionType.RESTRICTED, from, until, "", reason);
    }

    /** 출입 제한 해제 또는 정기/임시 권한 중지. */
    public void release(String permissionId) {
        AccessPermission p = store.permissions.stream().filter(x -> x.getPermissionId().equals(permissionId))
                .findFirst().orElseThrow(() -> new BusinessException("해당 권한이 없습니다."));
        if (p.getStatus() != AccessPermissionStatus.ACTIVE)
            throw new BusinessException("이미 해제되었거나 만료된 권한입니다.");                         // 6a
        p.setStatus(p.getPermissionType() == AccessPermissionType.RESTRICTED
                ? AccessPermissionStatus.RELEASED : AccessPermissionStatus.SUSPENDED);
        EventLog.log("VEHICLE", "권한 해제/중지 " + p.getVehicleNumber() + " " + p.getPermissionType());
    }

    // ── 입차 판단에서 쓰는 조회 ──
    public boolean isRestricted(String number, LocalDateTime t) {
        return effective(number, AccessPermissionType.RESTRICTED, t).isPresent();
    }

    public Optional<AccessPermission> effective(String number, AccessPermissionType type, LocalDateTime t) {
        return store.permissions.stream()
                .filter(p -> p.getVehicleNumber().equals(number) && p.getPermissionType() == type)
                .filter(p -> p.isEffectiveAt(t)).findFirst();
    }

    /** 유효 기간이 지난 정기권이 있는지 (입차 시 "정기권 만료" 안내용). */
    public boolean hasExpiredRegular(String number, LocalDateTime t) {
        return store.permissions.stream().anyMatch(p -> p.getVehicleNumber().equals(number)
                && p.getPermissionType() == AccessPermissionType.REGULAR
                && !p.isEffectiveAt(t) && p.getStatus() == AccessPermissionStatus.EXPIRED);
    }

    public List<AccessPermission> permissions(AccessPermissionType type, boolean activeOnly) {
        LocalDateTime now = SimClock.now();
        return store.permissions.stream().filter(p -> type == null || p.getPermissionType() == type)
                .filter(p -> { p.isEffectiveAt(now); return !activeOnly || p.getStatus() == AccessPermissionStatus.ACTIVE; })
                .toList();
    }

    // ── 공통 검증 (중복 코드 방지) ──
    private void validatePeriod(LocalDateTime from, LocalDateTime until) {
        if (from == null) throw new BusinessException("시작 시각을 입력하세요.");
        if (until != null && !until.isAfter(from))
            throw new BusinessException("종료 시각이 시작 시각보다 빠르거나 같습니다.");
    }

    private void ensureNoOverlap(String number, AccessPermissionType type, LocalDateTime from, LocalDateTime until) {
        boolean dup = store.permissions.stream().anyMatch(p -> p.getVehicleNumber().equals(number)
                && p.getPermissionType() == type && p.getStatus() == AccessPermissionStatus.ACTIVE
                && p.overlaps(from, until));
        if (dup) throw new BusinessException("기간이 겹치는 " + type + " 권한이 이미 있습니다.");
    }

    private AccessPermission add(String number, AccessPermissionType type, LocalDateTime from,
                                 LocalDateTime until, String timeCondition, String reason) {
        AccessPermission p = new AccessPermission(IdGenerator.next("P"), number, type, from, until, timeCondition, reason);
        store.permissions.add(p);
        EventLog.log("VEHICLE", type + " 권한 등록 " + number);
        return p;
    }
}
