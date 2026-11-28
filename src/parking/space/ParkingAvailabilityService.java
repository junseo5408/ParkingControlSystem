package parking.space;

import java.util.ArrayList;
import java.util.List;

import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.SimClock;
import parking.enumeration.OccupancyStatus;
import parking.enumeration.ParkingSpaceType;
import parking.history.OccupancyHistory;
import parking.infra.DataStore;

/**
 * «business logic» 잔여 주차면 계산, 주차면 점유 상태 갱신, 구역·주차면 관리.
 * 잔여 주차면 = 운영 정원 − 진행 중인 주차 세션 수 (센서 값은 개별 주차면 표시에만 사용)
 */
public class ParkingAvailabilityService {
    private final DataStore store;
    private final ParkingLot lot;

    public ParkingAvailabilityService(DataStore store, ParkingLot lot) {
        this.store = store;
        this.lot = lot;
    }

    public ParkingLot lot() { return lot; }

    // ── 잔여 공간 조회 ──
    public int getAvailableCount() {
        return Math.max(0, lot.getOperatingCapacity() - activeSessionCount());
    }

    public int activeSessionCount() {
        return (int) store.sessions.stream().filter(s -> s.isActive()).count();
    }

    /** 구역별 현황 (관리자 화면과 운전자 키오스크가 같이 쓰는 함수). */
    public List<String> statusLines() {
        List<String> lines = new ArrayList<>();
        lines.add(String.format("%s  남은 주차면 %d / 운영 정원 %d %s", lot.getName(), getAvailableCount(),
                lot.getOperatingCapacity(), getAvailableCount() == 0 ? "[만차]" : ""));
        for (ParkingZone z : lot.getZones()) {
            long vacant = z.getSpaces().stream().filter(s -> s.isInService() && s.getOccupancyStatus() == OccupancyStatus.VACANT).count();
            long unknown = z.getSpaces().stream().filter(s -> s.isInService() && s.getOccupancyStatus() == OccupancyStatus.UNKNOWN).count();
            StringBuilder grid = new StringBuilder();
            z.getSpaces().forEach(s -> grid.append(s.cell()).append(' '));
            lines.add(String.format("  %s  빈칸 %d%s  %s", z.getZoneName(), vacant, unknown > 0 ? " (확인 불가 " + unknown + ")" : "", grid));
        }
        lines.add("  갱신 시각 " + SimClock.nowText() + "   ■점유 □빈칸 ?확인불가 ×이용중지");
        return lines;
    }

    // ── 주차면 점유 상태 갱신 (액터: 주차면 센서) ──
    public void updateOccupancy(String spaceId, OccupancyStatus status) {
        ParkingSpace space = lot.findSpace(spaceId).orElse(null);
        if (space == null) {                                                              // 등록되지 않은 센서/주차면
            EventLog.log("SPACE", "등록되지 않은 주차면 이벤트 거부: " + spaceId);
            return;
        }
        if (space.getOccupancyStatus() == status) return;                                // 같은 상태면 중복 변경 안 함
        space.updateOccupancy(status, SimClock.now());
        store.occupancyHistory.add(new OccupancyHistory(spaceId, SimClock.now(), status));
        EventLog.log("SPACE", spaceId + " → " + status);
    }

    // ── 주차 구역 및 주차면 관리 ──
    public ParkingZone addZone(String zoneId, String name, String location) {
        if (zoneId.isBlank() || name.isBlank()) throw new BusinessException("구역 ID와 이름은 필수입니다.");
        if (lot.getZones().stream().anyMatch(z -> z.getZoneId().equals(zoneId)))
            throw new BusinessException("이미 존재하는 구역 번호입니다.");
        ParkingZone z = new ParkingZone(zoneId, name, location);
        lot.getZones().add(z);
        return z;
    }

    public ParkingSpace addSpace(String zoneId, String spaceId, String location, ParkingSpaceType type) {
        ParkingZone zone = lot.getZones().stream().filter(z -> z.getZoneId().equals(zoneId)).findFirst()
                .orElseThrow(() -> new BusinessException("존재하지 않는 구역입니다."));
        if (spaceId.isBlank()) throw new BusinessException("주차면 번호는 필수입니다.");
        if (lot.findSpace(spaceId).isPresent()) throw new BusinessException("이미 존재하는 주차면 번호입니다.");
        ParkingSpace s = new ParkingSpace(spaceId, location, type, "");
        zone.getSpaces().add(s);
        return s;
    }

    /** 전용 주차구역 지정/해제. GENERAL로 바꾸면 해제. */
    public void designate(String spaceId, ParkingSpaceType type, String eligibleGroup) {
        ParkingSpace s = space(spaceId);
        if (type != ParkingSpaceType.GENERAL && s.getSpaceType() != ParkingSpaceType.GENERAL && s.getSpaceType() != type)
            throw new BusinessException("이미 다른 용도로 지정된 주차면입니다: " + s.getSpaceType() + ". 먼저 해제하세요.");
        s.setSpaceType(type);
        s.setEligibleUserGroup(type == ParkingSpaceType.GENERAL ? "" : eligibleGroup);
    }

    public void setInService(String spaceId, boolean inService) {
        ParkingSpace s = space(spaceId);
        if (!inService && s.getOccupancyStatus() == OccupancyStatus.OCCUPIED)
            throw new BusinessException("사용 중인 주차면은 이용 중지할 수 없습니다.");
        s.setInService(inService);
    }

    public void setCapacity(int capacity) {
        if (capacity < activeSessionCount())
            throw new BusinessException("현재 주차 중인 차량 수(" + activeSessionCount() + ")보다 작게 설정할 수 없습니다.");
        lot.setOperatingCapacity(capacity);
    }

    public boolean spaceExists(String spaceId) { return lot.findSpace(spaceId).isPresent(); }

    private ParkingSpace space(String spaceId) {
        return lot.findSpace(spaceId).orElseThrow(() -> new BusinessException("존재하지 않는 주차면입니다."));
    }
}
