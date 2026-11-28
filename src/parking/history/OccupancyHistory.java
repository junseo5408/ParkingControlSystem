package parking.history;

import java.time.LocalDateTime;

import parking.enumeration.OccupancyStatus;

/** «entity» 주차면 점유 상태 변화 기록. */
public class OccupancyHistory {
    private final String spaceIdentifier;
    private final LocalDateTime observedAt;
    private final OccupancyStatus occupancyStatus;

    public OccupancyHistory(String spaceIdentifier, LocalDateTime observedAt, OccupancyStatus occupancyStatus) {
        this.spaceIdentifier = spaceIdentifier;
        this.observedAt = observedAt;
        this.occupancyStatus = occupancyStatus;
    }

    public String getSpaceIdentifier() { return spaceIdentifier; }
    public LocalDateTime getObservedAt() { return observedAt; }
    public OccupancyStatus getOccupancyStatus() { return occupancyStatus; }
}
