package parking.vehicle;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.Set;

import parking.common.SimClock;
import parking.enumeration.AccessPermissionStatus;
import parking.enumeration.AccessPermissionType;

/**
 * «entity» 차량 출입 권한 (정기 이용 / 임시 방문 / 출입 제한).
 * 세 종류를 permissionType 하나로 구분한다. 연관: AccessPermission 0..* — 0..* ParkingZone (허용 구역)
 */
public class AccessPermission {
    private final String permissionId;
    private final String vehicleNumber;
    private final AccessPermissionType permissionType;
    private final LocalDateTime validFrom;
    private final LocalDateTime validUntil;   // null이면 기한 없음
    private final String timeCondition;       // "HH:mm-HH:mm", 빈 값이면 하루 종일
    private final String reason;              // 방문 목적 또는 출입 제한 사유
    private AccessPermissionStatus status = AccessPermissionStatus.ACTIVE;
    private final Set<String> allowedZoneIds = new LinkedHashSet<>();

    public AccessPermission(String permissionId, String vehicleNumber, AccessPermissionType permissionType,
                            LocalDateTime validFrom, LocalDateTime validUntil, String timeCondition, String reason) {
        this.permissionId = permissionId;
        this.vehicleNumber = vehicleNumber;
        this.permissionType = permissionType;
        this.validFrom = validFrom;
        this.validUntil = validUntil;
        this.timeCondition = timeCondition == null ? "" : timeCondition;
        this.reason = reason == null ? "" : reason;
    }

    /** 지정 시각에 이 권한이 실제로 적용되는가. 기한이 지났으면 상태를 만료로 바꾼다. */
    public boolean isEffectiveAt(LocalDateTime t) {
        if (status == AccessPermissionStatus.ACTIVE && validUntil != null && t.isAfter(validUntil)) {
            status = AccessPermissionStatus.EXPIRED;
        }
        if (status != AccessPermissionStatus.ACTIVE || t.isBefore(validFrom)) return false;
        return withinTimeCondition(t.toLocalTime());
    }

    private boolean withinTimeCondition(LocalTime time) {
        if (timeCondition.isBlank()) return true;
        String[] p = timeCondition.split("-");
        LocalTime from = LocalTime.parse(p[0].trim());
        LocalTime to = LocalTime.parse(p[1].trim());
        return !time.isBefore(from) && time.isBefore(to);
    }

    /** 기간이 겹치는지 (중복 등록 검사용). */
    public boolean overlaps(LocalDateTime from, LocalDateTime until) {
        LocalDateTime myEnd = validUntil == null ? LocalDateTime.MAX : validUntil;
        LocalDateTime otherEnd = until == null ? LocalDateTime.MAX : until;
        return !from.isAfter(myEnd) && !validFrom.isAfter(otherEnd);
    }

    public static boolean isValidTimeCondition(String s) {
        if (s == null || s.isBlank()) return true;
        return s.matches("\\d{2}:\\d{2}-\\d{2}:\\d{2}");
    }

    public String getPermissionId() { return permissionId; }
    public String getVehicleNumber() { return vehicleNumber; }
    public AccessPermissionType getPermissionType() { return permissionType; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public LocalDateTime getValidUntil() { return validUntil; }
    public String getReason() { return reason; }
    public AccessPermissionStatus getStatus() { return status; }
    public void setStatus(AccessPermissionStatus status) { this.status = status; }
    public Set<String> getAllowedZoneIds() { return allowedZoneIds; }

    @Override
    public String toString() {
        return String.format("%s  %s  [%s/%s]  %s ~ %s%s%s", permissionId, vehicleNumber, permissionType, status,
                SimClock.format(validFrom), SimClock.format(validUntil),
                timeCondition.isBlank() ? "" : "  시간:" + timeCondition,
                reason.isBlank() ? "" : "  (" + reason + ")");
    }
}
