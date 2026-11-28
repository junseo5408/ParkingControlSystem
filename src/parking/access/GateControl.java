package parking.access;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.common.SimClock;
import parking.enumeration.GateDirection;
import parking.fee.PaymentControl;
import parking.infra.DataStore;
import parking.iot.Barrier;
import parking.iot.Camera;
import parking.iot.DeviceGateway;
import parking.iot.DeviceMessage;
import parking.iot.DisplayBoard;
import parking.iot.IotDeviceControl;
import parking.space.ParkingLot;

/**
 * «coordinator» 입차·출차 흐름 조정 (Gate.direction으로 입구/출구 구분).
 * 유스케이스: 차량번호 인식(2.1), 입차 처리(2.2), 출차 처리(2.3)
 *
 * 시뮬레이터 메시지
 *   CAMERA G1 READ 12가3456 0.95   번호판 촬영 결과 (신뢰도 생략 시 0.95)
 *   CAMERA G1 NOIMAGE              카메라 이미지 수신 실패 (E1)
 *   VSENSOR G1 PASSED              차량이 차단기를 통과함
 *   BARRIER G1 ACK OPEN|CLOSE      차단기 동작 완료 / BARRIER G1 ERROR 내용
 *   KIOSK G1 MANUAL 12가3456       키오스크에서 차량번호 직접 입력 (인식 실패 시)
 */
public class GateControl implements BarrierControl.Listener {
    public static final int MAX_RECAPTURE = 3;

    private final DataStore store;
    private final ParkingLot lot;
    private final LicensePlateRecognizer recognizer;
    private final AccessPolicyEvaluator evaluator;
    private final PaymentControl paymentControl;
    private final IotDeviceControl iot;
    private final Map<String, Gate> gates = new LinkedHashMap<>();
    private final Map<String, BarrierControl> barrierControls = new LinkedHashMap<>();
    private final Map<String, Integer> recaptureCount = new HashMap<>();
    private final Map<String, ParkingSession> waitingPassage = new HashMap<>();   // 게이트별 통과 대기 세션
    private final Map<String, String> waitingPayment = new HashMap<>();         // 출구에서 정산을 기다리는 차량

    public GateControl(DataStore store, ParkingLot lot, LicensePlateRecognizer recognizer, AccessPolicyEvaluator evaluator,
                       PaymentControl paymentControl, IotDeviceControl iot, DeviceGateway gateway) {
        this.store = store;
        this.lot = lot;
        this.recognizer = recognizer;
        this.evaluator = evaluator;
        this.paymentControl = paymentControl;
        this.iot = iot;
        gateway.onMessage("CAMERA", this::onCameraMessage);
        gateway.onMessage("VSENSOR", m -> withGate(m, g -> barrierControls.get(g.getGateId()).onPassed()));
        gateway.onMessage("BARRIER", this::onBarrierMessage);
        iot.addRecoveryListener(device -> {
            if (device instanceof Barrier b) onBarrierRecovered(b.getConnectionTarget());
        });
    }

    /** 차단기 고장으로 멈춰 있던 차량이 있으면, 복구 즉시 차단기를 다시 연다. */
    private void onBarrierRecovered(String gateId) {
        BarrierControl bc = barrierControls.get(gateId);
        if (bc == null || !bc.recoverIfDeviceRepaired()) return;
        ParkingSession waiting = waitingPassage.get(gateId);
        if (waiting != null && bc.openForVehicle()) {
            log(gates.get(gateId), "차단기 복구 → " + waiting.getVehicleNumber() + " 처리 재개");
            display(gates.get(gateId), waiting.getVehicleNumber() + " 진행하세요");
        }
    }

    public void addGate(Gate gate) { gates.put(gate.getGateId(), gate); }

    /** 게이트에 차단기를 연결하고 차단기 제어 절차를 만든다. (Gate 1 — 1 Barrier) */
    public BarrierControl attachBarrier(String gateId, Barrier barrier) {
        Gate gate = gates.get(gateId);
        BarrierControl bc = new BarrierControl(gate, barrier, store, iot);
        bc.setListener(this);
        barrierControls.put(gate.getGateId(), bc);
        return bc;
    }

    public List<BarrierControl> barrierControls() { return List.copyOf(barrierControls.values()); }
    public boolean gateExists(String gateId) { return gates.containsKey(gateId); }

    // ── 2.1 차량번호 인식 ──
    private void onCameraMessage(DeviceMessage m) {
        withGate(m, gate -> {
            switch (m.action()) {
                case "READ" -> {
                    double conf;
                    try { conf = Double.parseDouble(m.arg(1, "0.95")); } catch (NumberFormatException e) { conf = 0; }
                    onPlateRead(gate, m.arg(0, "?"), conf);
                }
                case "NOIMAGE" -> {                                                  // E1 카메라 응답 없음
                    iot.find(Camera.class, gate.getGateId())
                            .ifPresent(c -> iot.reportFault(c.getDeviceId(), "이미지 수신 실패", "번호판 이미지를 받지 못함"));
                    display(gate, "번호 인식 실패, 키오스크에서 입력해 주세요");
                }
                default -> EventLog.log("GATE", "알 수 없는 카메라 메시지: " + m.action());
            }
        });
    }

    private void onPlateRead(Gate gate, String raw, double confidence) {
        Optional<String> plate = recognizer.recognize(raw, confidence);
        if (plate.isEmpty()) {                                                       // 4a 재촬영
            int n = recaptureCount.merge(gate.getGateId(), 1, Integer::sum);
            if (n <= MAX_RECAPTURE) {
                log(gate, "인식 실패(" + raw + ", 신뢰도 " + confidence + ") → 재촬영 " + n + "/" + MAX_RECAPTURE);
                display(gate, "잠시 정지해 주세요 (재촬영 " + n + "/" + MAX_RECAPTURE + ")");
                iot.find(Camera.class, gate.getGateId()).ifPresent(Camera::requestRecapture);
            } else {                                                                 // 4b 수동 입력
                recaptureCount.remove(gate.getGateId());
                log(gate, "재촬영 모두 실패 → 키오스크 수동 입력 요청");
                display(gate, "번호 인식 실패, 키오스크에서 입력해 주세요 (manual 명령)");
            }
            return;
        }
        recaptureCount.remove(gate.getGateId());
        proceed(gate, plate.get(), "img/" + gate.getGateId() + "/" + System.currentTimeMillis() + ".jpg");
    }

    /** 키오스크 수동 입력 (KIOSK G1 MANUAL 번호). */
    public void onManualInput(String gateId, String raw) {
        Gate gate = gates.get(gateId);
        if (gate == null) return;
        String plate = raw.trim().toUpperCase();
        if (!LicensePlateRecognizer.isValidFormat(plate)) {
            display(gate, "차량번호 형식이 올바르지 않습니다");
            return;
        }
        proceed(gate, plate, "manual-input");
    }

    /** 인식 확정 → 기록 저장, 전광판 표시, 입차/출차 처리로 넘김 (차량번호 인식 5~7단계). */
    private void proceed(Gate gate, String plate, String imagePath) {
        LicensePlateRecognitionRecord rec = new LicensePlateRecognitionRecord(IdGenerator.next("LR"), plate,
                SimClock.now(), gate.getGateId(), imagePath);
        store.recognitionRecords.add(rec);
        log(gate, "번호 인식 확정 " + plate);
        if (gate.getDirection() == GateDirection.ENTRY) handleEntry(gate, plate, rec);
        else handleExit(gate, plate, rec);
    }

    // ── 2.2 입차 처리 ──
    private void handleEntry(Gate gate, String plate, LicensePlateRecognitionRecord rec) {
        if (waitingPassage.containsKey(gate.getGateId())) {
            display(gate, "앞 차량 처리 중입니다. 잠시 기다려 주세요");
            return;
        }
        Optional<ParkingSession> dup = store.activeSession(plate);
        if (dup.isPresent()) {                                                       // 3a 중복 입차
            display(gate, plate + " 관리자 확인 중");
            iot.notifyAdmin("중복 입차 의심: " + plate + " 은(는) 이미 주차 중입니다 (" + dup.get().getSessionId() + ")");
            return;
        }
        AccessPolicyEvaluator.EntryDecision d = evaluator.evaluateEntry(plate, SimClock.now());
        if (!d.approved()) {                                                         // 5a 만차, 출입 제한, 운영 시간 외
            log(gate, plate + " 입차 거부: " + d.message());
            display(gate, plate + " 입차 불가: " + d.message());
            return;
        }
        ParkingSession s = new ParkingSession(IdGenerator.next("S"), plate, d.category(), SimClock.now(), gate.getGateId());
        store.sessions.add(s);
        rec.setSession(s);
        lot.changePendingEntryCount(1);
        waitingPassage.put(gate.getGateId(), s);
        log(gate, plate + " 입차 승인 (" + d.category() + ") 세션 " + s.getSessionId());
        if (!barrierControls.get(gate.getGateId()).openForVehicle()) return;         // 차단기 이상 → onBarrierFault
        display(gate, d.message() + plate + " 입차하세요");
    }

    // ── 2.3 출차 처리 ──
    private void handleExit(Gate gate, String plate, LicensePlateRecognitionRecord rec) {
        if (waitingPassage.containsKey(gate.getGateId())) {
            display(gate, "앞 차량 처리 중입니다. 잠시 기다려 주세요");
            return;
        }
        Optional<ParkingSession> found = store.activeSession(plate);
        if (found.isEmpty()) {                                                       // 3a 입차 기록 없음
            display(gate, "관리자를 호출합니다");
            iot.notifyAdmin("입차 기록 없음: " + plate + " 이(가) " + gate.getGateId() + " 에서 출차를 시도했습니다");
            return;
        }
        ParkingSession s = found.get();
        rec.setSession(s);
        int outstanding = paymentControl.outstandingAt(s, SimClock.now());          // 확장 지점: 정산 확인
        if (outstanding > 0) {                                                       // 4a/4b → 요금 정산(3.1)
            waitingPayment.put(gate.getGateId(), plate);
            log(gate, plate + " 미정산 " + outstanding + "원");
            display(gate, String.format("%s 정산이 필요합니다: %,d원 (키오스크에서 결제)", plate, outstanding));
            return;
        }
        waitingPayment.remove(gate.getGateId());
        s.close(SimClock.now(), gate.getGateId());
        waitingPassage.put(gate.getGateId(), s);
        log(gate, plate + " 출차 승인, 세션 종료 " + s.getSessionId());
        if (!barrierControls.get(gate.getGateId()).openForVehicle()) return;
        display(gate, plate + " 안녕히 가세요");
    }

    /** 요금 정산 완료 후, 출구에서 기다리던 차량이면 출차를 이어서 진행 (출차 처리 4a-2). */
    public void resumeExitAfterPayment(String plate) {
        waitingPayment.entrySet().stream().filter(e -> e.getValue().equals(plate)).findFirst().ifPresent(e -> {
            Gate gate = gates.get(e.getKey());
            proceed(gate, plate, "after-payment");
        });
    }

    // ── 차단기 절차 결과 (BarrierControl.Listener) ──
    @Override
    public void onPassageCompleted(Gate gate) {
        ParkingSession s = waitingPassage.remove(gate.getGateId());
        if (s == null) { log(gate, "원격 개방 상태에서 차량 통과"); return; }
        if (gate.getDirection() == GateDirection.ENTRY) {
            lot.changePendingEntryCount(-1);
            log(gate, s.getVehicleNumber() + " 입차 완료");
        } else {
            log(gate, s.getVehicleNumber() + " 출차 완료 (" + s.durationMinutes(SimClock.now()) + "분, 납부 "
                    + paymentControl.paidAmount(s) + "원)");
        }
    }

    @Override
    public void onPassageTimeout(Gate gate) {
        ParkingSession s = waitingPassage.remove(gate.getGateId());
        if (s == null) return;
        if (gate.getDirection() == GateDirection.ENTRY) {                           // 입차 8a: 세션 롤백
            s.cancel();
            lot.changePendingEntryCount(-1);
            log(gate, s.getVehicleNumber() + " 통과하지 않음 → 입차 취소");
        } else {                                                                     // 출차 7a: 출차 기록 되돌림
            s.reopen();
            log(gate, s.getVehicleNumber() + " 통과하지 않음 → 출차 기록 되돌림");
        }
        display(gate, "통과가 확인되지 않아 처리를 취소했습니다");
    }

    @Override
    public void onBarrierFault(Gate gate, String reason) {
        display(gate, reason + ", 관리자를 호출합니다");
    }

    /** 시뮬레이션 시간이 흐를 때마다 호출 (통과 대기 30초 판단). */
    public void tick(LocalDateTime now) {
        barrierControls.values().forEach(bc -> bc.tick(now));
    }

    // ── 공통 함수 ──
    private void onBarrierMessage(DeviceMessage m) {
        withGate(m, gate -> {
            BarrierControl bc = barrierControls.get(gate.getGateId());
            if (m.action().equals("ACK")) bc.onAck(m.arg(0, "").toUpperCase());
            else if (m.action().equals("ERROR")) bc.onError(String.join(" ", m.args()));
        });
    }

    private void withGate(DeviceMessage m, java.util.function.Consumer<Gate> action) {
        Gate gate = gates.get(m.target());
        if (gate == null) { EventLog.log("GATE", "알 수 없는 게이트: " + m.target()); return; }
        action.accept(gate);
    }

    private void display(Gate gate, String text) {
        iot.find(DisplayBoard.class, gate.getGateId()).ifPresent(d -> d.show(text));
    }

    private void log(Gate gate, String msg) { EventLog.log("GATE", gate.getGateId() + " " + msg); }
}
