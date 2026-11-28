package parking.enumeration;

public enum BarrierControlResult {
    SUCCESS("성공"), NO_RESPONSE("응답 없음"), FAILED("실행 실패");

    private final String label;
    BarrierControlResult(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
