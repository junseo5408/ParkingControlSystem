package parking.iot;

/** «input» 주차면 점유 센서. 연관: ParkingSpaceSensor 0..1 — 1 ParkingSpace (connectionTarget = 주차면 ID) */
public class ParkingSpaceSensor extends IotDevice {
    public ParkingSpaceSensor(String deviceId, String location, String spaceId, DeviceGateway gateway) {
        super(deviceId, location, spaceId, gateway);
    }

    @Override public String typeName() { return "주차면센서"; }
}
