package parking.operation;

import java.time.LocalDateTime;

import parking.common.SimClock;

/** «entity» 임시 휴장 기간. */
public class TemporaryClosure {
    private final String closureId;
    private final LocalDateTime startAt;
    private final LocalDateTime endAt;
    private final String reason;

    public TemporaryClosure(String closureId, LocalDateTime startAt, LocalDateTime endAt, String reason) {
        this.closureId = closureId;
        this.startAt = startAt;
        this.endAt = endAt;
        this.reason = reason == null ? "" : reason;
    }

    public boolean covers(LocalDateTime t) { return !t.isBefore(startAt) && t.isBefore(endAt); }

    public boolean overlaps(LocalDateTime s, LocalDateTime e) { return s.isBefore(endAt) && startAt.isBefore(e); }

    public String getReason() { return reason; }

    @Override
    public String toString() {
        return closureId + "  " + SimClock.format(startAt) + " ~ " + SimClock.format(endAt) + (reason.isBlank() ? "" : "  (" + reason + ")");
    }
}
