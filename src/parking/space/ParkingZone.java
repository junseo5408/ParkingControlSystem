package parking.space;

import java.util.ArrayList;
import java.util.List;

/** «entity» 주차 구역. 연관: ParkingZone 1 ◆— 1..* ParkingSpace */
public class ParkingZone {
    private final String zoneId;
    private final String zoneName;
    private final String location;
    private final List<ParkingSpace> spaces = new ArrayList<>();

    public ParkingZone(String zoneId, String zoneName, String location) {
        this.zoneId = zoneId;
        this.zoneName = zoneName;
        this.location = location;
    }

    public String getZoneId() { return zoneId; }
    public String getZoneName() { return zoneName; }
    public List<ParkingSpace> getSpaces() { return spaces; }

    @Override
    public String toString() { return zoneId + " " + zoneName + " (" + location + ", " + spaces.size() + "면)"; }
}
