package parking.access;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import parking.common.SimClock;
import parking.enumeration.EntryVehicleCategory;
import parking.enumeration.ParkingSessionStatus;
import parking.fee.ParkingSettlement;
import parking.fee.Payment;

/**
 * «entity» 차량 한 대의 주차 이용 한 건 (입차 ~ 출차).
 * 연관: ParkingSession 1 — 0..1 ParkingSettlement, 1 — 0..* Payment
 */
public class ParkingSession {
    private final String sessionId;
    private String vehicleNumber;
    private final EntryVehicleCategory entryCategory;
    private LocalDateTime entryTime;
    private final String entryGateIdentifier;
    private LocalDateTime exitTime;
    private String exitGateIdentifier;
    private ParkingSessionStatus status = ParkingSessionStatus.PARKED;
    private ParkingSettlement settlement;
    private final List<Payment> payments = new ArrayList<>();

    public ParkingSession(String sessionId, String vehicleNumber, EntryVehicleCategory entryCategory,
                          LocalDateTime entryTime, String entryGateIdentifier) {
        this.sessionId = sessionId;
        this.vehicleNumber = vehicleNumber;
        this.entryCategory = entryCategory;
        this.entryTime = entryTime;
        this.entryGateIdentifier = entryGateIdentifier;
    }

    public boolean isActive() { return status == ParkingSessionStatus.PARKED; }

    /** 출차 처리 5단계: 출차 시각 기록, 세션 종료. */
    public void close(LocalDateTime at, String gateId) {
        this.exitTime = at;
        this.exitGateIdentifier = gateId;
        this.status = ParkingSessionStatus.EXITED;
    }

    /** 출차 처리 7a: 차량이 통과하지 않아 출차 기록을 되돌림. */
    public void reopen() {
        this.exitTime = null;
        this.exitGateIdentifier = null;
        this.status = ParkingSessionStatus.PARKED;
    }

    /** 입차 처리 8a: 차량이 통과하지 않아 입차 취소. */
    public void cancel() { this.status = ParkingSessionStatus.CANCELLED; }

    public long durationMinutes(LocalDateTime now) {
        LocalDateTime end = exitTime != null ? exitTime : now;
        return Math.max(0, Duration.between(entryTime, end).toMinutes());
    }

    public String getSessionId() { return sessionId; }
    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String n) { this.vehicleNumber = n; }
    public EntryVehicleCategory getEntryCategory() { return entryCategory; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public void setEntryTime(LocalDateTime t) { this.entryTime = t; }
    public String getEntryGateIdentifier() { return entryGateIdentifier; }
    public LocalDateTime getExitTime() { return exitTime; }
    public void setExitTime(LocalDateTime t) { this.exitTime = t; }
    public String getExitGateIdentifier() { return exitGateIdentifier; }
    public ParkingSessionStatus getStatus() { return status; }
    public ParkingSettlement getSettlement() { return settlement; }
    public void setSettlement(ParkingSettlement s) { this.settlement = s; }
    public List<Payment> getPayments() { return payments; }

    @Override
    public String toString() {
        return String.format("%s  %-9s %-4s  입차 %s(%s)  출차 %s%s  %s  %d분", sessionId, vehicleNumber, entryCategory,
                SimClock.format(entryTime), entryGateIdentifier, SimClock.format(exitTime),
                exitGateIdentifier == null ? "" : "(" + exitGateIdentifier + ")", status, durationMinutes(SimClock.now()));
    }
}
