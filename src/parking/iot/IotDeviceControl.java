package parking.iot;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.common.SimClock;
import parking.enumeration.ConnectionStatus;
import parking.enumeration.DeviceOperationStatus;
import parking.enumeration.RepairRequestStatus;
import parking.infra.AdminAlert;
import parking.infra.DataStore;

/**
 * «coordinator» 장치 등록·상태 감시·이상 알림 조정.
 * 유스케이스: IoT 장치 등록 및 관리, IoT 장치 이상 감지 및 알림, 주차 시설 수리 요청 등록
 */
public class IotDeviceControl {
    public static final List<String> DEVICE_TYPES = List.of("카메라", "차단기", "전광판", "통과감지기", "주차면센서");

    private final DataStore store;
    private final DeviceGateway gateway;
    private final Map<String, IotDevice> devices = new LinkedHashMap<>();
    private final List<Consumer<IotDevice>> recoveryListeners = new ArrayList<>();
    private Predicate<String> gateExists = g -> true;
    private Predicate<String> spaceExists = s -> true;

    public IotDeviceControl(DataStore store, DeviceGateway gateway) {
        this.store = store;
        this.gateway = gateway;
        gateway.onMessage("DEVICE", this::onDeviceMessage);
        gateway.onConnectionChanged(this::onConnectionChanged);
    }

    public void setTargetValidators(Predicate<String> gateExists, Predicate<String> spaceExists) {
        this.gateExists = gateExists;
        this.spaceExists = spaceExists;
    }

    // ── 장치 등록 및 관리 ──
    public IotDevice register(String type, String deviceId, String location, String target) {
        if (deviceId == null || deviceId.isBlank() || target == null || target.isBlank())
            throw new BusinessException("장치 식별번호와 연결 대상은 필수입니다.");
        if (devices.containsKey(deviceId))
            throw new BusinessException("이미 등록된 장치 식별번호입니다: " + deviceId);
        boolean spaceDevice = type.equals("주차면센서");
        if (spaceDevice ? !spaceExists.test(target) : !gateExists.test(target))
            throw new BusinessException("연결 대상이 존재하지 않습니다: " + target);
        IotDevice d = switch (type) {
            case "카메라" -> new Camera(deviceId, location, target, gateway);
            case "차단기" -> new Barrier(deviceId, location, target, gateway);
            case "전광판" -> new DisplayBoard(deviceId, location, target, gateway);
            case "통과감지기" -> new VehicleSensor(deviceId, location, target, gateway);
            case "주차면센서" -> new ParkingSpaceSensor(deviceId, location, target, gateway);
            default -> throw new BusinessException("알 수 없는 장치 유형입니다.");
        };
        d.setConnectionStatus(gateway.isConnected() ? ConnectionStatus.ONLINE : ConnectionStatus.OFFLINE);
        devices.put(deviceId, d);
        EventLog.log("IOT", "장치 등록 " + d.getDeviceId() + " (" + type + " → " + target + ")");
        return d;
    }

    public void changeLocation(String deviceId, String location) {
        get(deviceId).setInstallationLocation(location);
    }

    public IotDevice get(String deviceId) {
        IotDevice d = devices.get(deviceId);
        if (d == null) throw new BusinessException("등록되지 않은 장치입니다: " + deviceId);
        return d;
    }

    public List<IotDevice> devices() { return new ArrayList<>(devices.values()); }

    /** 대상(게이트/주차면)에 연결된 특정 종류의 장치를 찾는다. */
    public <T extends IotDevice> Optional<T> find(Class<T> kind, String target) {
        return devices.values().stream().filter(kind::isInstance)
                .filter(d -> d.getConnectionTarget().equals(target)).map(kind::cast).findFirst();
    }

    // ── 이상 감지 및 알림 ──
    private void onConnectionChanged(boolean connected) {
        devices.values().forEach(d -> d.setConnectionStatus(connected ? ConnectionStatus.ONLINE : ConnectionStatus.OFFLINE));
        if (!connected) {
            notifyAdmin("현장 장치(시뮬레이터)와 통신이 끊겼습니다. 모든 장치가 연결 끊김 상태입니다.");
            return;
        }
        // 다시 연결되면 통신 문제로 생긴 "응답 없음" 고장은 자동 복구 (복구 이력 기록)
        store.faults.stream().filter(f -> f.isOpen() && f.getFaultType().equals("응답 없음")).toList()
                .forEach(f -> recover(f.getDevice().getDeviceId()));
    }

    private void onDeviceMessage(DeviceMessage m) {
        // DEVICE CAM-G1 FAULT 설명... / DEVICE CAM-G1 RECOVER
        if (!devices.containsKey(m.target())) {
            EventLog.log("IOT", "등록되지 않은 장치의 상태 보고 무시: " + m.target());
            return;
        }
        switch (m.action()) {
            case "FAULT" -> reportFault(m.target(), "장치 보고", String.join(" ", m.args()));
            case "RECOVER" -> recover(m.target());
            default -> EventLog.log("IOT", "알 수 없는 장치 상태: " + m.action());
        }
    }

    /** 고장 등록과 관리자 알림. 같은 장치의 같은 오류가 이미 열려 있으면 중복 알림하지 않는다. */
    public DeviceFault reportFault(String deviceId, String faultType, String description) {
        IotDevice d = get(deviceId);
        d.setOperationStatus(DeviceOperationStatus.FAULT);
        Optional<DeviceFault> open = store.faults.stream()
                .filter(f -> f.isOpen() && f.getDevice() == d && f.getFaultType().equals(faultType)).findFirst();
        if (open.isPresent()) return open.get();
        LocalDateTime now = SimClock.now();
        DeviceFault f = new DeviceFault(IdGenerator.next("F"), d, faultType, now, description);
        store.faults.add(f);
        String msg = "장치 이상: " + d.getDeviceId() + "(" + d.typeName() + ", " + d.getConnectionTarget() + ") " + faultType
                + (description.isBlank() ? "" : " - " + description);
        notifyAdmin(msg);
        f.markAlerted(msg, now);
        return f;
    }

    public void recover(String deviceId) {
        IotDevice d = get(deviceId);
        d.setOperationStatus(DeviceOperationStatus.NORMAL);
        store.faults.stream().filter(f -> f.isOpen() && f.getDevice() == d).forEach(f -> f.resolve(SimClock.now()));
        EventLog.log("IOT", "장치 복구 " + deviceId);
        recoveryListeners.forEach(l -> l.accept(d));
    }

    /** 장치가 복구되면 알려 달라고 등록 (예: 출입 제어가 멈춰 있던 차단기 절차를 다시 진행). */
    public void addRecoveryListener(Consumer<IotDevice> listener) { recoveryListeners.add(listener); }

    public List<DeviceFault> openFaults() { return store.faults.stream().filter(DeviceFault::isOpen).toList(); }

    /** 관리자 알림 등록 (출입 제어의 중복 입차, 입차 기록 없음 등도 이 함수를 같이 쓴다). */
    public void notifyAdmin(String message) {
        store.alerts.add(new AdminAlert(SimClock.now(), message));
        EventLog.log("ALERT", message);
    }

    public List<AdminAlert> alerts() { return List.copyOf(store.alerts); }

    public long unreadAlertCount() { return store.alerts.stream().filter(a -> !a.isRead()).count(); }

    // ── 수리 요청 ──
    public RepairRequest registerRepair(String facilityType, String location, String summary, String description) {
        if (facilityType.isBlank() || location.isBlank() || summary.isBlank())
            throw new BusinessException("시설물 종류, 고장 위치, 고장 내용은 필수입니다.");                  // 6a
        store.repairRequests.stream().filter(r -> r.getStatus() != RepairRequestStatus.COMPLETED
                        && r.getFacilityType().equals(facilityType) && r.getFaultLocation().equals(location))
                .findFirst().ifPresent(r -> { throw new BusinessException("같은 시설물의 미처리 요청이 이미 있습니다: " + r); }); // 6b
        RepairRequest r = new RepairRequest(IdGenerator.next("R"), facilityType, location, summary, description);
        store.repairRequests.add(r);
        EventLog.log("IOT", "수리 요청 등록 " + facilityType + " @ " + location);
        return r;
    }

    public List<RepairRequest> repairRequests() { return List.copyOf(store.repairRequests); }
}
