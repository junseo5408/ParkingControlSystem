package parking.access;

import java.time.Duration;
import java.time.LocalDateTime;

import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.common.SimClock;
import parking.enumeration.BarrierCommand;
import parking.enumeration.BarrierControlResult;
import parking.enumeration.BarrierControlState;
import parking.enumeration.BarrierPositionStatus;
import parking.enumeration.ConnectionStatus;
import parking.infra.DataStore;
import parking.iot.Barrier;
import parking.iot.IotDeviceControl;
import parking.operation.AdminAccount;

/**
 * «state dependent control» 출입구 하나의 차단기 제어 절차.
 * 상태(BarrierControlState)와 사건(승인, 장치 응답, 통과 감지, 시간 경과, 원격 명령)에 따라 동작한다.
 *
 *   IDLE ─open→ OPENING ─ACK→ WAITING_PASSAGE ─통과→ CLOSING ─ACK→ IDLE
 *                               └─30초 경과→ CLOSING (입차 취소/출차 되돌림)
 *   (원격) HOLD_OPEN → HELD_OPEN ─RESUME_AUTO→ CLOSING
 *   전송 실패 → NO_RESPONSE,  장치 ERROR → FAULT
 */
public class BarrierControl {

    /** 차단기 절차 결과를 출입 제어(GateControl)에 알리는 통로. */
    public interface Listener {
        void onPassageCompleted(Gate gate);
        void onPassageTimeout(Gate gate);
        void onBarrierFault(Gate gate, String reason);
    }

    public static final Duration PASSAGE_TIMEOUT = Duration.ofSeconds(30);

    private BarrierControlState controlState = BarrierControlState.IDLE;
    private LocalDateTime passageDeadline;
    private final Gate gate;
    private final Barrier barrier;
    private final DataStore store;
    private final IotDeviceControl iot;
    private Listener listener;
    private BarrierControlRecord pendingRecord;     // 장치 응답을 기다리는 원격 제어 이력

    public BarrierControl(Gate gate, Barrier barrier, DataStore store, IotDeviceControl iot) {
        this.gate = gate;
        this.barrier = barrier;
        this.store = store;
        this.iot = iot;
    }

    public void setListener(Listener l) { this.listener = l; }

    // ── 자동 제어 (입차/출차 승인 시) ──
    public boolean openForVehicle() {
        recoverIfDeviceRepaired();
        if (controlState == BarrierControlState.HELD_OPEN) return true;        // 열림 고정 중: 통과만 기록 (BR-GATE-01)
        if (controlState == BarrierControlState.FAULT || controlState == BarrierControlState.NO_RESPONSE) return false;
        return sendOpen();
    }

    // ── 장치 응답 ──
    public void onAck(String command) {
        if (command.equals("OPEN")) {
            barrier.setPositionStatus(BarrierPositionStatus.OPEN);
            if (controlState == BarrierControlState.OPENING) {
                controlState = BarrierControlState.WAITING_PASSAGE;
                passageDeadline = SimClock.now().plus(PASSAGE_TIMEOUT);
            }
        } else if (command.equals("CLOSE")) {
            barrier.setPositionStatus(BarrierPositionStatus.CLOSED);
            controlState = BarrierControlState.IDLE;
            passageDeadline = null;
        }
        completeRecord(BarrierControlResult.SUCCESS, null);
        log("장치 응답 " + command + " → " + controlState);
    }

    public void onError(String detail) {
        controlState = BarrierControlState.FAULT;
        iot.reportFault(barrier.getDeviceId(), "동작 실패", detail);
        completeRecord(BarrierControlResult.FAILED, detail);
        log("장치 오류 → FAULT " + detail);
        listener.onBarrierFault(gate, "차단기 동작 실패");
    }

    // ── 통과 감지 ──
    public void onPassed() {
        switch (controlState) {
            case WAITING_PASSAGE -> {
                listener.onPassageCompleted(gate);
                sendClose();                                                  // 통과 후 닫기 (BR-GATE-03: 통과 전에는 닫지 않음)
            }
            case HELD_OPEN -> listener.onPassageCompleted(gate);
            default -> log("차단기가 열려 있지 않은 상태의 통과 신호 무시 (" + controlState + ")");
        }
    }

    // ── 시간 경과 ──
    public void tick(LocalDateTime now) {
        if (controlState == BarrierControlState.WAITING_PASSAGE && now.isAfter(passageDeadline)) {
            log("30초 안에 통과하지 않음 → 닫기");
            listener.onPassageTimeout(gate);
            sendClose();
        }
    }

    // ── 원격 제어 (관리자) ──
    public BarrierControlRecord remoteCommand(AdminAccount admin, BarrierCommand cmd, String reason) {
        recoverIfDeviceRepaired();
        if (controlState == BarrierControlState.FAULT || controlState == BarrierControlState.NO_RESPONSE)
            throw new BusinessException("원격 제어를 할 수 없는 상태입니다(" + controlState + "). 현장 조치가 필요합니다."); // 4a
        if (cmd == BarrierCommand.CLOSE && controlState == BarrierControlState.WAITING_PASSAGE)
            throw new BusinessException("차량 통과를 기다리는 중이라 닫을 수 없습니다. (안전 규칙)");                    // 7a
        BarrierControlRecord rec = new BarrierControlRecord(IdGenerator.next("BC"), barrier.getDeviceId(),
                admin.getLoginId(), cmd, reason, SimClock.now());
        store.barrierRecords.add(rec);
        pendingRecord = rec;
        boolean sent = switch (cmd) {
            case OPEN -> sendOpen();                                      // 통과 또는 30초 후 자동으로 닫힘 (BR-GATE-02)
            case CLOSE, RESUME_AUTO -> sendClose();
            case HOLD_OPEN -> {
                boolean ok = barrier.open();
                if (ok) controlState = BarrierControlState.HELD_OPEN; else toNoResponse();
                yield ok;
            }
        };
        if (!sent) completeRecord(BarrierControlResult.NO_RESPONSE, "명령 전달 실패");
        EventLog.log("BARRIER", gate.getGateId() + " 원격 제어 " + cmd + " by " + admin.getLoginId() + " (" + reason + ")");
        return rec;
    }

    // ── 내부 동작 (중복 방지용 공통 함수) ──
    private boolean sendOpen() {
        if (!barrier.open()) { toNoResponse(); return false; }
        controlState = BarrierControlState.OPENING;
        return true;
    }

    private boolean sendClose() {
        if (!barrier.close()) { toNoResponse(); return false; }
        controlState = BarrierControlState.CLOSING;
        return true;
    }

    private void toNoResponse() {
        controlState = BarrierControlState.NO_RESPONSE;
        barrier.setConnectionStatus(ConnectionStatus.NO_RESPONSE);
        iot.reportFault(barrier.getDeviceId(), "응답 없음", "명령 전달 실패");
        log("명령 전달 실패 → NO_RESPONSE");
        listener.onBarrierFault(gate, "차단기 응답 없음");
    }

    /** 장치가 복구(연결 + 정상)되었으면 고장 상태에서 대기 상태로 돌아온다. @return 복구로 상태가 바뀌었으면 true */
    public boolean recoverIfDeviceRepaired() {
        if ((controlState == BarrierControlState.FAULT || controlState == BarrierControlState.NO_RESPONSE) && barrier.isUsable()) {
            controlState = BarrierControlState.IDLE;
            log("장치 복구 확인 → IDLE");
            return true;
        }
        return false;
    }

    private void completeRecord(BarrierControlResult result, String detail) {
        if (pendingRecord != null) {
            pendingRecord.complete(result, barrier.getPositionStatus(), detail);
            pendingRecord = null;
        }
    }

    private void log(String msg) { EventLog.log("BARRIER", gate.getGateId() + " " + msg); }

    public Gate getGate() { return gate; }
    public BarrierControlState getControlState() { recoverIfDeviceRepaired(); return controlState; }

    @Override
    public String toString() {
        return String.format("%s 차단기(%s)  상태:%s  위치:%s  장치:%s", gate, barrier.getDeviceId(), getControlState(),
                barrier.getPositionStatus(), barrier.getOperationStatus());
    }
}
