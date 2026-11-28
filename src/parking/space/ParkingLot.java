package parking.space;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import parking.common.BusinessException;
import parking.common.IdGenerator;
import parking.operation.OperatingHours;
import parking.operation.TemporaryClosure;

/**
 * «entity» 주차장.
 * 연관: ParkingLot 1 ◆— 1..* ParkingZone, ◆— 0..7 OperatingHours, ◆— 0..* TemporaryClosure
 */
public class ParkingLot {
    private final String lotId;
    private final String name;
    private int operatingCapacity;
    private int pendingEntryCount;              // 입차 승인 후 차단기 통과를 기다리는 차량 수
    private int longStayThresholdMinutes;
    private final List<ParkingZone> zones = new ArrayList<>();
    private final List<OperatingHours> operatingHours = new ArrayList<>();
    private final List<TemporaryClosure> closures = new ArrayList<>();

    public ParkingLot(String lotId, String name, int operatingCapacity, int longStayThresholdMinutes) {
        this.lotId = lotId;
        this.name = name;
        this.operatingCapacity = operatingCapacity;
        this.longStayThresholdMinutes = longStayThresholdMinutes;
    }

    /** 신규 입차가 가능한지. 가능하면 empty, 아니면 사유. (기존 주차 차량의 출차는 항상 허용) */
    public Optional<String> closedReason(LocalDateTime t) {
        for (TemporaryClosure c : closures)
            if (c.covers(t)) return Optional.of("임시 휴장 중입니다" + (c.getReason().isBlank() ? "" : " (" + c.getReason() + ")"));
        Optional<OperatingHours> h = operatingHours.stream().filter(o -> o.getDayOfWeek() == t.getDayOfWeek()).findFirst();
        if (h.isEmpty() || !h.get().isOpenAt(t.toLocalTime())) return Optional.of("운영 시간이 아닙니다");
        return Optional.empty();
    }

    // ── 운영 시간 및 임시 휴장 관리 ──
    public void setOperatingHours(DayOfWeek day, LocalTime open, LocalTime close) {
        if (close.isBefore(open)) throw new BusinessException("종료 시각이 시작 시각보다 빠릅니다.");   // 6a
        operatingHours.removeIf(o -> o.getDayOfWeek() == day);
        operatingHours.add(new OperatingHours(day, open, close));
        operatingHours.sort((a, b) -> a.getDayOfWeek().compareTo(b.getDayOfWeek()));
    }

    public TemporaryClosure addClosure(LocalDateTime start, LocalDateTime end, String reason) {
        if (!end.isAfter(start)) throw new BusinessException("휴장 종료 시각이 시작 시각보다 빠르거나 같습니다."); // 6a
        closures.stream().filter(c -> c.overlaps(start, end)).findFirst()
                .ifPresent(c -> { throw new BusinessException("기존 휴장 일정과 겹칩니다: " + c); });         // 6b
        TemporaryClosure c = new TemporaryClosure(IdGenerator.next("C"), start, end, reason);
        closures.add(c);
        return c;
    }

    public void removeClosure(TemporaryClosure c) { closures.remove(c); }

    public Optional<ParkingSpace> findSpace(String spaceId) {
        return zones.stream().flatMap(z -> z.getSpaces().stream()).filter(s -> s.getSpaceId().equals(spaceId)).findFirst();
    }

    public List<ParkingSpace> allSpaces() { return zones.stream().flatMap(z -> z.getSpaces().stream()).toList(); }

    public String getLotId() { return lotId; }
    public String getName() { return name; }
    public int getOperatingCapacity() { return operatingCapacity; }
    public void setOperatingCapacity(int c) { this.operatingCapacity = c; }
    public int getPendingEntryCount() { return pendingEntryCount; }
    public void changePendingEntryCount(int delta) { pendingEntryCount = Math.max(0, pendingEntryCount + delta); }
    public int getLongStayThresholdMinutes() { return longStayThresholdMinutes; }
    public void setLongStayThresholdMinutes(int m) { this.longStayThresholdMinutes = m; }
    public List<ParkingZone> getZones() { return zones; }
    public List<OperatingHours> getOperatingHours() { return operatingHours; }
    public List<TemporaryClosure> getClosures() { return closures; }
}
