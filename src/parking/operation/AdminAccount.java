package parking.operation;

import java.time.LocalDateTime;

import parking.enumeration.AccountStatus;

/** «entity» 관리자 계정. passwordCredential은 "솔트:해시" 형식 (원문 비밀번호는 저장하지 않음). */
public class AdminAccount {
    private final String accountId;
    private final String loginId;
    private final String passwordCredential;
    private AccountStatus accountStatus = AccountStatus.ACTIVE;
    private int failedLoginCount;
    private LocalDateTime lockedAt;      // 잠금 30분 후 자동 해제 판단용

    public AdminAccount(String accountId, String loginId, String passwordCredential) {
        this.accountId = accountId;
        this.loginId = loginId;
        this.passwordCredential = passwordCredential;
    }

    public String getAccountId() { return accountId; }
    public String getLoginId() { return loginId; }
    public String getPasswordCredential() { return passwordCredential; }
    public AccountStatus getAccountStatus() { return accountStatus; }
    public void setAccountStatus(AccountStatus s) { this.accountStatus = s; }
    public int getFailedLoginCount() { return failedLoginCount; }
    public void setFailedLoginCount(int n) { this.failedLoginCount = n; }
    public LocalDateTime getLockedAt() { return lockedAt; }
    public void setLockedAt(LocalDateTime t) { this.lockedAt = t; }
}
