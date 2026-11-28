package parking.iot;

/** «input» 출입구 번호판 촬영 카메라. 시뮬레이터에서 "CAMERA G1 READ 번호 신뢰도"를 보낸다. */
public class Camera extends IotDevice {
    public Camera(String deviceId, String location, String gateId, DeviceGateway gateway) {
        super(deviceId, location, gateId, gateway);
    }

    @Override public String typeName() { return "카메라"; }

    /** 차량번호 인식 대안 흐름 4a: 재촬영 요청. */
    public void requestRecapture() {
        gateway.send(DeviceMessage.format("CAMERA", getConnectionTarget(), "RECAPTURE"));
    }
}
