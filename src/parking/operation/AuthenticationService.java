package parking.operation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.common.SimClock;
import parking.enumeration.AccountStatus;
import parking.infra.DataStore;

/**
 * «business logic» 비밀번호 확인, 실패 횟수와 계정 잠금 판단.
 * 유스케이스: 관리자 로그인 (5회 실패 시 30분 잠금, 계정당 세션 1개)
 */
public class AuthenticationService {
    public static final int MAX_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(30);
    private final DataStore store;

    public AuthenticationService(DataStore store) { this.store = store; }

    public AdminAccount createAccount(String loginId, String password) {
        AdminAccount a = new AdminAccount(IdGenerator.next("A"), loginId, hash(password, newSalt()));
        store.accounts.add(a);
        return a;
    }

    public AdminSession login(String loginId, String password) {
        if (loginId.isBlank() || password.isBlank()) throw new BusinessException("아이디와 비밀번호를 입력하세요."); // 4a
        AdminAccount acc = store.accounts.stream().filter(a -> a.getLoginId().equals(loginId)).findFirst().orElse(null);
        if (acc == null) {
            EventLog.log("AUTH", "로그인 실패 (계정 없음) " + loginId);
            throw new BusinessException("아이디 또는 비밀번호가 올바르지 않습니다.");                        // 5a (구분하지 않음)
        }
        LocalDateTime now = SimClock.now();
        if (acc.getAccountStatus() == AccountStatus.LOCKED) {                                              // 6a
            if (Duration.between(acc.getLockedAt(), now).compareTo(LOCK_DURATION) >= 0) {
                acc.setAccountStatus(AccountStatus.ACTIVE);
                acc.setFailedLoginCount(0);
            } else {
                throw new BusinessException("계정이 잠겨 있습니다. 잠시 후 다시 시도하세요.");
            }
        }
        if (acc.getAccountStatus() == AccountStatus.DISABLED) throw new BusinessException("사용할 수 없는 계정입니다."); // 6b
        if (!matches(password, acc.getPasswordCredential())) {
            acc.setFailedLoginCount(acc.getFailedLoginCount() + 1);
            EventLog.log("AUTH", "로그인 실패 " + loginId + " (" + acc.getFailedLoginCount() + "회)");
            if (acc.getFailedLoginCount() >= MAX_FAILURES) {                                                 // 5b
                acc.setAccountStatus(AccountStatus.LOCKED);
                acc.setLockedAt(now);
                throw new BusinessException("로그인 시도 횟수를 초과하여 계정이 30분간 잠깁니다.");
            }
            throw new BusinessException("아이디 또는 비밀번호가 올바르지 않습니다.");
        }
        store.adminSessions.stream().filter(s -> s.isActive() && s.getAccount() == acc).forEach(AdminSession::end); // 7a
        AdminSession session = new AdminSession(IdGenerator.next("AS"), now, acc);
        store.adminSessions.add(session);
        acc.setFailedLoginCount(0);
        EventLog.log("AUTH", "로그인 성공 " + loginId);
        return session;
    }

    public void logout(AdminSession session) {
        session.end();
        EventLog.log("AUTH", "로그아웃 " + session.getAccount().getLoginId());
    }

    // ── 비밀번호 해시 (솔트 + SHA-256) ──
    private static String newSalt() {
        byte[] b = new byte[8];
        new SecureRandom().nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    private static String hash(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((salt + password).getBytes(StandardCharsets.UTF_8));
            return salt + ":" + HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean matches(String password, String credential) {
        String salt = credential.substring(0, credential.indexOf(':'));
        return hash(password, salt).equals(credential);
    }
}
