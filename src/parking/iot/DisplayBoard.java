package parking.iot;

/** «output» 출입구 전광판. */
public class DisplayBoard extends IotDevice {
    public DisplayBoard(String deviceId, String location, String gateId, DeviceGateway gateway) {
        super(deviceId, location, gateId, gateway);
    }

    @Override public String typeName() { return "전광판"; }

    public void show(String text) {
        gateway.send(DeviceMessage.format("DISPLAY", getConnectionTarget(), "SHOW", text));
    }
}
