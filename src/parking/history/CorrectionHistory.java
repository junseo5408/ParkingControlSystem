package parking.history;

import java.time.LocalDateTime;

import parking.access.ParkingSession;
import parking.common.SimClock;

/** «entity» 입·출차 기록 정정 이력. 연관: CorrectionHistory 0..* — 1 ParkingSession, 0..* — 1 AdminAccount */
public class CorrectionHistory {
    private final String correctionId;
    private final LocalDateTime correctedAt;
    private final String administratorIdentifier;
    private final String targetField;
    private final String beforeValue;
    private final String afterValue;
    private final String reason;
    private final ParkingSession session;

    public CorrectionHistory(String correctionId, LocalDateTime correctedAt, String administratorIdentifier, String targetField,
                             String beforeValue, String afterValue, String reason, ParkingSession session) {
        this.correctionId = correctionId;
        this.correctedAt = correctedAt;
        this.administratorIdentifier = administratorIdentifier;
        this.targetField = targetField;
        this.beforeValue = beforeValue;
        this.afterValue = afterValue;
        this.reason = reason;
        this.session = session;
    }

    @Override
    public String toString() {
        return String.format("%s  %s  %s  %s: %s → %s  사유:%s  (관리자 %s)", correctionId, SimClock.format(correctedAt),
                session.getSessionId(), targetField, beforeValue, afterValue, reason, administratorIdentifier);
    }
}
