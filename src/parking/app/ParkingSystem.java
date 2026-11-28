package parking.app;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;

import parking.access.AccessPolicyEvaluator;
import parking.access.BarrierControlInteraction;
import parking.access.Gate;

import parking.access.GateControl;
import parking.access.LicensePlateRecognizer;
import parking.common.EventLog;
import parking.common.SimClock;
import parking.enumeration.GateDirection;
import parking.enumeration.OccupancyStatus;
import parking.enumeration.ParkingSpaceType;
import parking.fee.ParkingFeeCalculator;
import parking.fee.ParkingFeePolicyInteraction;
import parking.fee.PaymentControl;
import parking.fee.PaymentInteraction;
import parking.fee.PaymentProxy;
import parking.history.HistoryInteraction;
import parking.history.HistoryService;
import parking.infra.DataStore;
import parking.iot.AdministratorAlertInteraction;
import parking.iot.Barrier;
import parking.iot.DeviceGateway;
import parking.iot.IotDeviceControl;
import parking.iot.IotDeviceInteraction;
import parking.operation.AdminAccount;
import parking.operation.AdminSession;
import parking.operation.AuthenticationService;
import parking.operation.ParkingOperationInteraction;
import parking.space.ParkingAvailabilityService;
import parking.space.ParkingLot;
import parking.space.ParkingSpaceInteraction;
import parking.vehicle.VehicleAccessService;
import parking.vehicle.VehicleManagementInteraction;

/**
 * 객체 생성과 연결 (구현 보조 클래스).
 * 클래스 다이어그램의 객체들을 만들고, 시뮬레이터 메시지를 담당 클래스에 연결하고, 시연용 기본 데이터를 넣는다.
 */
public class ParkingSystem {
    final DataStore store = new DataStore();
    final DeviceGateway gateway = new DeviceGateway();
    final ParkingLot lot = new ParkingLot("LOT1", "전북대 스마트 주차장", 6, 72 * 60);

    final VehicleAccessService vehicleService = new VehicleAccessService(store);
    final ParkingAvailabilityService availability = new ParkingAvailabilityService(store, lot);
    final IotDeviceControl iot = new IotDeviceControl(store, gateway);
    final ParkingFeeCalculator feeCalculator = new ParkingFeeCalculator(store);
    final PaymentControl paymentControl = new PaymentControl(store, feeCalculator, new PaymentProxy(), vehicleService);
    final GateControl gateControl;
    final AuthenticationService auth = new AuthenticationService(store);
    final HistoryService history = new HistoryService(store, lot);

    AdminSession adminSession;

    // 화면(경계 클래스)
    final VehicleManagementInteraction vehicleUi;
    final BarrierControlInteraction barrierUi;
    final ParkingFeePolicyInteraction feePolicyUi;
    final PaymentInteraction paymentUi;
    final ParkingSpaceInteraction spaceUi;
    final IotDeviceInteraction deviceUi;
    final AdministratorAlertInteraction alertUi;
    final ParkingOperationInteraction operationUi;
    final HistoryInteraction historyUi;

    public ParkingSystem() {
        AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator(vehicleService, availability);
        gateControl = new GateControl(store, lot, new LicensePlateRecognizer(), evaluator, paymentControl, iot, gateway);
        iot.setTargetValidators(gateControl::gateExists, availability::spaceExists);

        vehicleUi = new VehicleManagementInteraction(vehicleService);
        barrierUi = new BarrierControlInteraction(gateControl, store, this::currentAdmin);
        feePolicyUi = new ParkingFeePolicyInteraction(feeCalculator);
        paymentUi = new PaymentInteraction(paymentControl, gateControl, gateway);
        spaceUi = new ParkingSpaceInteraction(availability);
        deviceUi = new IotDeviceInteraction(iot);
        alertUi = new AdministratorAlertInteraction(iot);
        operationUi = new ParkingOperationInteraction(auth, lot, history, this::currentAdmin);
        historyUi = new HistoryInteraction(history, this::currentAdmin);

        wireMessages();
        loadDemoData();
    }

    AdminAccount currentAdmin() { return adminSession.getAccount(); }

    String currentAdminName() { return adminSession == null ? "-" : adminSession.getAccount().getLoginId(); }

    /** 시뮬레이터 메시지 중 장치 클래스에 속하지 않는 것(키오스크, 주차면, 시간)을 담당 클래스로 연결. */
    private void wireMessages() {
        gateway.onMessage("KIOSK", m -> {
            switch (m.action()) {
                case "MANUAL" -> gateControl.onManualInput(m.target(), m.arg(0, ""));
                case "SPACES" -> gateway.showOnKiosk(m.target(), spaceUi.kioskText());
                default -> paymentUi.handle(m);                       // QUOTE, PAY
            }
        });
        gateway.onMessage("SPACE", m -> availability.updateOccupancy(m.target(),
                m.action().equals("OCCUPIED") ? OccupancyStatus.OCCUPIED : OccupancyStatus.VACANT));
        gateway.onMessage("TIME", m -> {
            long sec = Long.parseLong(m.arg(0, "0"));
            SimClock.advance(Duration.ofSeconds(sec));
            EventLog.log("TIME", "시뮬레이션 시간 +" + sec + "초 → " + SimClock.nowText());
            gateControl.tick(SimClock.now());
        });
    }

    /** 시연용 기본 데이터. */
    private void loadDemoData() {
        for (DayOfWeek d : DayOfWeek.values()) lot.setOperatingHours(d, LocalTime.MIDNIGHT, LocalTime.MIDNIGHT); // 24시간

        availability.addZone("A", "A구역", "지상 1층");
        availability.addSpace("A", "A-01", "지상 1층", ParkingSpaceType.GENERAL);
        availability.addSpace("A", "A-02", "지상 1층", ParkingSpaceType.GENERAL);
        availability.addSpace("A", "A-03", "지상 1층", ParkingSpaceType.EV);
        availability.addZone("B", "B구역", "지하 1층");
        availability.addSpace("B", "B-01", "지하 1층", ParkingSpaceType.DISABLED);
        availability.addSpace("B", "B-02", "지하 1층", ParkingSpaceType.GENERAL);
        availability.addSpace("B", "B-03", "지하 1층", ParkingSpaceType.LIGHT_VEHICLE);

        gateControl.addGate(new Gate("G1", GateDirection.ENTRY));
        gateControl.addGate(new Gate("G2", GateDirection.EXIT));
        for (String g : new String[]{"G1", "G2"}) {
            String where = g.equals("G1") ? "입구" : "출구";
            iot.register("카메라", "CAM-" + g, where, g);
            iot.register("차단기", "BAR-" + g, where, g);
            iot.register("전광판", "DSP-" + g, where, g);
            iot.register("통과감지기", "VS-" + g, where, g);
        }
        gateControl.attachBarrier("G1", iot.find(Barrier.class, "G1").orElseThrow());
        gateControl.attachBarrier("G2", iot.find(Barrier.class, "G2").orElseThrow());
        for (var s : lot.allSpaces()) {
            iot.register("주차면센서", "PS-" + s.getSpaceId(), s.getLocation(), s.getSpaceId());
            s.updateOccupancy(OccupancyStatus.VACANT, SimClock.now());      // 시연 시작 시 모두 빈칸
        }

        feeCalculator.addPolicy(1000, 2000, 10, 30, "LIGHT:50,EV:30", 20000, SimClock.now().minusYears(1));

        auth.createAccount("admin", "admin1234");
        vehicleService.registerVehicle("34나5678", "교직원 김정기", false, false);
        vehicleService.grantRegular("34나5678", SimClock.now().minusMonths(1), SimClock.now().plusMonths(5), "", java.util.Set.of());
        vehicleService.registerVehicle("56다7890", "학생 이경차", true, false);
        vehicleService.restrict("99하9999", "반복 무단 주차", SimClock.now().minusDays(1), null);
    }
}
