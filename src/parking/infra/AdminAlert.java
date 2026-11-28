package parking.infra;

import java.time.LocalDateTime;

import parking.common.SimClock;

/** 관리자 알림 한 건 (장치 장애, 중복 입차, 입차 기록 없음 등). 구현 보조 클래스. */
public class AdminAlert {
    private final LocalDateTime at;
    private final String message;
    private boolean read;

    public AdminAlert(LocalDateTime at, String message) {
        this.at = at;
        this.message = message;
    }

    public LocalDateTime getAt() { return at; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public void markRead() { read = true; }

    @Override
    public String toString() {
        return (read ? "  " : "● ") + SimClock.format(at) + "  " + message;
    }
}
