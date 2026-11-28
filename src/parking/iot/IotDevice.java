package parking.iot;

import parking.enumeration.ConnectionStatus;
import parking.enumeration.DeviceOperationStatus;

/**
 * «entity» {abstract} 주차장 IoT 장치의 공통 등록 정보.
 * 하위 클래스: Camera, Barrier, DisplayBoard, VehicleSensor, ParkingSpaceSensor
 */
public abstract class IotDevice {
    private final String deviceId;
    private String installationLocation;
    private final String connectionTarget;     // 게이트 ID(G1) 또는 주차면 ID(A-01)
    private ConnectionStatus connectionStatus = ConnectionStatus.OFFLINE;
    private DeviceOperationStatus operationStatus = DeviceOperationStatus.NORMAL;
    protected final DeviceGateway gateway;

    protected IotDevice(String deviceId, String installationLocation, String connectionTarget, DeviceGateway gateway) {
        this.deviceId = deviceId;
        this.installationLocation = installationLocation;
        this.connectionTarget = connectionTarget;
        this.gateway = gateway;
    }

    /** 장치 종류 이름 (목록 표시용). */
    public abstract String typeName();

    public boolean isUsable() {
        return connectionStatus == ConnectionStatus.ONLINE && operationStatus == DeviceOperationStatus.NORMAL;
    }

    public String getDeviceId() { return deviceId; }
    public String getInstallationLocation() { return installationLocation; }
    public void setInstallationLocation(String loc) { this.installationLocation = loc; }
    public String getConnectionTarget() { return connectionTarget; }
    public ConnectionStatus getConnectionStatus() { return connectionStatus; }
    public void setConnectionStatus(ConnectionStatus s) { this.connectionStatus = s; }
    public DeviceOperationStatus getOperationStatus() { return operationStatus; }
    public void setOperationStatus(DeviceOperationStatus s) { this.operationStatus = s; }

    @Override
    public String toString() {
        return String.format("%-8s %-10s 대상:%-5s 위치:%-10s 연결:%s 상태:%s", deviceId, typeName(),
                connectionTarget, installationLocation, connectionStatus, operationStatus);
    }
}
