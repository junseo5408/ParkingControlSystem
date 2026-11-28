package parking.operation;

import java.time.LocalDateTime;

/** «entity» 관리자 로그인 세션. 연관: AdminSession 0..1 — 1 AdminAccount */
public class AdminSession {
    private final String sessionId;
    private final LocalDateTime authenticatedAt;
    private final AdminAccount account;
    private boolean active = true;

    public AdminSession(String sessionId, LocalDateTime authenticatedAt, AdminAccount account) {
        this.sessionId = sessionId;
        this.authenticatedAt = authenticatedAt;
        this.account = account;
    }

    public String getSessionId() { return sessionId; }
    public LocalDateTime getAuthenticatedAt() { return authenticatedAt; }
    public AdminAccount getAccount() { return account; }
    public boolean isActive() { return active; }
    public void end() { active = false; }
}
