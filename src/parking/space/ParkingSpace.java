package parking.space;

import java.time.LocalDateTime;

import parking.common.SimClock;
import parking.enumeration.OccupancyStatus;
import parking.enumeration.ParkingSpaceType;

/** «entity» 개별 주차면. */
public class ParkingSpace {
    private final String spaceId;
    private final String location;
    private ParkingSpaceType spaceType;
    private String eligibleUserGroup;
    private OccupancyStatus occupancyStatus = OccupancyStatus.UNKNOWN;
    private boolean isInService = true;
    private LocalDateTime occupancyUpdatedAt;

    public ParkingSpace(String spaceId, String location, ParkingSpaceType spaceType, String eligibleUserGroup) {
        this.spaceId = spaceId;
        this.location = location;
        this.spaceType = spaceType;
        this.eligibleUserGroup = eligibleUserGroup == null ? "" : eligibleUserGroup;
    }

    public void updateOccupancy(OccupancyStatus status, LocalDateTime at) {
        this.occupancyStatus = status;
        this.occupancyUpdatedAt = at;
    }

    public String getSpaceId() { return spaceId; }
    public String getLocation() { return location; }
    public ParkingSpaceType getSpaceType() { return spaceType; }
    public void setSpaceType(ParkingSpaceType t) { this.spaceType = t; }
    public String getEligibleUserGroup() { return eligibleUserGroup; }
    public void setEligibleUserGroup(String g) { this.eligibleUserGroup = g; }
    public OccupancyStatus getOccupancyStatus() { return occupancyStatus; }
    public boolean isInService() { return isInService; }
    public void setInService(boolean v) { this.isInService = v; }

    /** 현황 그리드용 짧은 표시. ■ 점유, □ 빈칸, ? 확인 불가, × 이용 중지 */
    public String cell() {
        String mark = !isInService ? "×" : switch (occupancyStatus) {
            case OCCUPIED -> "■";
            case VACANT -> "□";
            case UNKNOWN -> "?";
        };
        String tag = switch (spaceType) {
            case DISABLED -> "장애";
            case EV -> "EV";
            case LIGHT_VEHICLE -> "경";
            default -> "";
        };
        return "[" + spaceId + " " + mark + (tag.isEmpty() ? "" : " " + tag) + "]";
    }

    @Override
    public String toString() {
        return String.format("%s  %s  용도:%s%s  %s  운영:%s  갱신:%s", spaceId, location, spaceType,
                eligibleUserGroup.isBlank() ? "" : "(" + eligibleUserGroup + ")", occupancyStatus,
                isInService ? "O" : "중지", SimClock.format(occupancyUpdatedAt));
    }
}
