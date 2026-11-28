package parking.iot;

/** «input» 차단기 통과 감지기. 시뮬레이터에서 "VSENSOR G1 PASSED" 이벤트로 전달된다. */
public class VehicleSensor extends IotDevice {
    public VehicleSensor(String deviceId, String location, String gateId, DeviceGateway gateway) {
        super(deviceId, location, gateId, gateway);
    }

    @Override public String typeName() { return "통과감지기"; }
}
