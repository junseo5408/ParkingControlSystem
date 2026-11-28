package parking.access;

import java.time.LocalDateTime;

import parking.common.SimClock;
import parking.enumeration.BarrierCommand;
import parking.enumeration.BarrierControlResult;
import parking.enumeration.BarrierPositionStatus;

/** «entity» 차단기 원격 제어 이력. 기록은 수정·삭제하지 않는다 (결과만 장치 응답으로 확정). */
public class BarrierControlRecord {
    private final String controlRecordId;
    private final String barrierIdentifier;
    private final String administratorIdentifier;
    private final BarrierCommand command;
    private final String reason;
    private final LocalDateTime controlledAt;
    private BarrierControlResult result;
    private BarrierPositionStatus finalState;
    private String errorDetail = "";

    public BarrierControlRecord(String controlRecordId, String barrierIdentifier, String administratorIdentifier,
                                BarrierCommand command, String reason, LocalDateTime controlledAt) {
        this.controlRecordId = controlRecordId;
        this.barrierIdentifier = barrierIdentifier;
        this.administratorIdentifier = administratorIdentifier;
        this.command = command;
        this.reason = reason;
        this.controlledAt = controlledAt;
    }

    void complete(BarrierControlResult result, BarrierPositionStatus finalState, String errorDetail) {
        if (this.result != null) return;          // 결과는 한 번만 확정
        this.result = result;
        this.finalState = finalState;
        this.errorDetail = errorDetail == null ? "" : errorDetail;
    }

    @Override
    public String toString() {
        return String.format("%s  %s  %s  %s  사유:%s  결과:%s  최종:%s%s", controlRecordId, SimClock.format(controlledAt),
                barrierIdentifier, command, reason, result == null ? "응답 대기" : result,
                finalState == null ? "-" : finalState, errorDetail.isBlank() ? "" : "  오류:" + errorDetail);
    }
}
