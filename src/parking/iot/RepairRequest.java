package parking.iot;

import parking.enumeration.RepairRequestStatus;

/** «entity» 주차 시설 수리 요청. */
public class RepairRequest {
    private final String requestId;
    private final String facilityType;
    private final String faultLocation;
    private final String faultSummary;
    private final String description;
    private RepairRequestStatus status = RepairRequestStatus.WAITING;

    public RepairRequest(String requestId, String facilityType, String faultLocation, String faultSummary, String description) {
        this.requestId = requestId;
        this.facilityType = facilityType;
        this.faultLocation = faultLocation;
        this.faultSummary = faultSummary;
        this.description = description;
    }

    public String getFacilityType() { return facilityType; }
    public String getFaultLocation() { return faultLocation; }
    public RepairRequestStatus getStatus() { return status; }
    public void setStatus(RepairRequestStatus status) { this.status = status; }

    @Override
    public String toString() {
        return String.format("%s  [%s] %s @ %s  %s  (%s)", requestId, status, facilityType, faultLocation, faultSummary, description);
    }
}
