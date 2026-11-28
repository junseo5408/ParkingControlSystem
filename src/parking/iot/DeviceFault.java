package parking.iot;

import java.time.LocalDateTime;

import parking.common.SimClock;
import parking.enumeration.FaultStatus;

/** «entity» 장치 고장 기록과 관리자 알림 정보. 연관: DeviceFault 0..* — 1 IotDevice */
public class DeviceFault {
    private final String faultId;
    private final IotDevice device;
    private final String faultType;
    private final LocalDateTime detectedAt;
    private final String description;
    private FaultStatus status = FaultStatus.DETECTED;
    private String alertMessage;
    private LocalDateTime alertedAt;
    private LocalDateTime resolvedAt;

    public DeviceFault(String faultId, IotDevice device, String faultType, LocalDateTime detectedAt, String description) {
        this.faultId = faultId;
        this.device = device;
        this.faultType = faultType;
        this.detectedAt = detectedAt;
        this.description = description;
    }

    public void markAlerted(String message, LocalDateTime at) {
        this.alertMessage = message;
        this.alertedAt = at;
        this.status = FaultStatus.ALERTED;
    }

    public void resolve(LocalDateTime at) {
        this.status = FaultStatus.RESOLVED;
        this.resolvedAt = at;
    }

    public boolean isOpen() { return status != FaultStatus.RESOLVED; }
    public IotDevice getDevice() { return device; }
    public String getFaultType() { return faultType; }
    public FaultStatus getStatus() { return status; }

    @Override
    public String toString() {
        return String.format("%s  %s  %s  감지:%s  상태:%s%s", faultId, device.getDeviceId(), faultType,
                SimClock.format(detectedAt), status,
                resolvedAt == null ? "" : "  복구:" + SimClock.format(resolvedAt));
    }
}
