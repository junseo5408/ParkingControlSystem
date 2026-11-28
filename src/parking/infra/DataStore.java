package parking.infra;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import parking.access.BarrierControlRecord;
import parking.access.LicensePlateRecognitionRecord;
import parking.access.ParkingSession;
import parking.fee.ParkingFeePolicy;
import parking.history.CorrectionHistory;
import parking.history.OccupancyHistory;
import parking.history.ParkingReport;
import parking.iot.DeviceFault;
import parking.iot.RepairRequest;
import parking.operation.AdminAccount;
import parking.operation.AdminSession;
import parking.operation.ParkingViolation;
import parking.vehicle.AccessPermission;
import parking.vehicle.Vehicle;

/**
 * 메모리 저장소 (구현 보조 클래스, 분석 클래스 다이어그램에는 없음).
 * DB 대신 목록으로 entity 객체를 보관한다. 업무 규칙은 여기 두지 않고 각 서비스/제어 클래스가 처리한다.
 */
public class DataStore {
    public final List<Vehicle> vehicles = new ArrayList<>();
    public final List<AccessPermission> permissions = new ArrayList<>();
    public final List<ParkingSession> sessions = new ArrayList<>();
    public final List<LicensePlateRecognitionRecord> recognitionRecords = new ArrayList<>();
    public final List<BarrierControlRecord> barrierRecords = new ArrayList<>();
    public final List<ParkingFeePolicy> feePolicies = new ArrayList<>();
    public final List<ParkingViolation> violations = new ArrayList<>();
    public final List<CorrectionHistory> corrections = new ArrayList<>();
    public final List<OccupancyHistory> occupancyHistory = new ArrayList<>();
    public final List<ParkingReport> reports = new ArrayList<>();
    public final List<DeviceFault> faults = new ArrayList<>();
    public final List<RepairRequest> repairRequests = new ArrayList<>();
    public final List<AdminAccount> accounts = new ArrayList<>();
    public final List<AdminSession> adminSessions = new ArrayList<>();
    public final List<AdminAlert> alerts = new ArrayList<>();

    /** 차량번호로 진행 중(주차 중)인 세션 찾기. 입차·출차·정산에서 같이 쓴다. */
    public Optional<ParkingSession> activeSession(String vehicleNumber) {
        return sessions.stream().filter(s -> s.isActive() && s.getVehicleNumber().equals(vehicleNumber)).findFirst();
    }
}
