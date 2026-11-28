package parking.common;

/**
 * 유스케이스 명세의 대안 흐름(입력 오류, 중복, 권한 없음 등)을 알리는 예외.
 * 화면(Interaction) 쪽에서 잡아서 메시지만 보여준다.
 */
public class BusinessException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public BusinessException(String message) { super(message); }
}
