package parking.access;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * «algorithm» 번호판 인식 결과 검증.
 * 실제 영상 인식 대신, 시뮬레이터가 보낸 문자열과 신뢰도를 받아 형식·신뢰도를 검증한다 (차량번호 인식 4단계).
 * 한글 입력이 어려운 콘솔을 위해 "12GA3456"처럼 영문 표기도 허용한다.
 */
public class LicensePlateRecognizer {
    public static final double MIN_CONFIDENCE = 0.8;
    private static final Pattern KOREAN = Pattern.compile("^\\d{2,3}[가-힣]\\d{4}$");
    private static final Pattern ROMAN = Pattern.compile("^\\d{2,3}[A-Z]{1,2}\\d{4}$");

    public static boolean isValidFormat(String plate) {
        return plate != null && (KOREAN.matcher(plate).matches() || ROMAN.matcher(plate).matches());
    }

    /** @return 인식 성공 시 확정 차량번호, 실패(형식 불일치·저신뢰) 시 empty */
    public Optional<String> recognize(String raw, double confidence) {
        if (raw == null || confidence < MIN_CONFIDENCE) return Optional.empty();
        String plate = raw.trim().toUpperCase();
        return isValidFormat(plate) ? Optional.of(plate) : Optional.empty();
    }
}
