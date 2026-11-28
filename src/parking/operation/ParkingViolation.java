package parking.operation;

import java.time.LocalDateTime;

import parking.common.SimClock;
import parking.enumeration.ViolationType;

/** «entity» 주차 위반 내역. 연관: ParkingViolation 0..* — 1 AdminAccount (등록한 관리자) */
public class ParkingViolation {
    private final String violationId;
    private final String vehicleNumber;
    private final ViolationType violationType;
    private final String location;
    private final LocalDateTime occurredAt;
    private final String description;
    private final AdminAccount registeredBy;

    public ParkingViolation(String violationId, String vehicleNumber, ViolationType violationType, String location,
                            LocalDateTime occurredAt, String description, AdminAccount registeredBy) {
        this.violationId = violationId;
        this.vehicleNumber = vehicleNumber;
        this.violationType = violationType;
        this.location = location;
        this.occurredAt = occurredAt;
        this.description = description;
        this.registeredBy = registeredBy;
    }

    public String getVehicleNumber() { return vehicleNumber; }
    public ViolationType getViolationType() { return violationType; }
    public LocalDateTime getOccurredAt() { return occurredAt; }

    @Override
    public String toString() {
        return String.format("%s  %s  %s  %s  %s  %s  (등록:%s)", violationId, vehicleNumber, violationType, location,
                SimClock.format(occurredAt), description, registeredBy.getLoginId());
    }
}
