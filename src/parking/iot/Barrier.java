package parking.iot;

import parking.enumeration.BarrierPositionStatus;

/** «input/output» 출입구 차단기. OPEN/CLOSE 명령을 보내고, 장치가 ACK/ERROR로 응답한다. */
public class Barrier extends IotDevice {
    private BarrierPositionStatus positionStatus = BarrierPositionStatus.CLOSED;

    public Barrier(String deviceId, String location, String gateId, DeviceGateway gateway) {
        super(deviceId, location, gateId, gateway);
    }

    @Override public String typeName() { return "차단기"; }

    /** @return 전송 성공 여부 (연결이 없으면 false → 응답 없음 처리) */
    public boolean open() { return gateway.send(DeviceMessage.format("BARRIER", getConnectionTarget(), "OPEN")); }

    public boolean close() { return gateway.send(DeviceMessage.format("BARRIER", getConnectionTarget(), "CLOSE")); }

    public BarrierPositionStatus getPositionStatus() { return positionStatus; }
    public void setPositionStatus(BarrierPositionStatus s) { this.positionStatus = s; }
}
