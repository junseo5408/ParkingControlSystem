package parking.access;

import java.time.LocalDateTime;
import java.util.Optional;

import parking.enumeration.AccessPermissionType;
import parking.enumeration.EntryVehicleCategory;
import parking.space.ParkingAvailabilityService;
import parking.vehicle.VehicleAccessService;

/**
 * «business logic» 출입 권한, 운영 시간, 잔여 주차면으로 입차 승인 판단.
 * (출입 제한 차량 관리, 방문 차량 임시 출입, 운영 시간 관리의 결과가 여기서 입차 판단에 반영된다)
 */
public class AccessPolicyEvaluator {

    public record EntryDecision(boolean approved, EntryVehicleCategory category, String message) { }

    private final VehicleAccessService vehicles;
    private final ParkingAvailabilityService availability;

    public AccessPolicyEvaluator(VehicleAccessService vehicles, ParkingAvailabilityService availability) {
        this.vehicles = vehicles;
        this.availability = availability;
    }

    public EntryDecision evaluateEntry(String plate, LocalDateTime now) {
        if (vehicles.isRestricted(plate, now)) return deny("출입 제한 차량입니다");
        Optional<String> closed = availability.lot().closedReason(now);
        if (closed.isPresent()) return deny(closed.get());

        EntryVehicleCategory category = EntryVehicleCategory.GENERAL;
        if (vehicles.effective(plate, AccessPermissionType.REGULAR, now).isPresent()) category = EntryVehicleCategory.REGULAR_PASS;
        else if (vehicles.effective(plate, AccessPermissionType.TEMPORARY, now).isPresent()) category = EntryVehicleCategory.VISITOR;

        // 정기권 차량은 전용 면이 확보되어 있다고 보고 만차 검사를 하지 않는다 (입차 처리 4b)
        if (category != EntryVehicleCategory.REGULAR_PASS && availability.getAvailableCount() <= 0) return deny("만차");

        String note = category == EntryVehicleCategory.GENERAL && vehicles.hasExpiredRegular(plate, now)
                ? "정기권이 만료되어 일반 요금이 적용됩니다. " : "";
        return new EntryDecision(true, category, note);
    }

    private EntryDecision deny(String reason) { return new EntryDecision(false, null, reason); }
}
