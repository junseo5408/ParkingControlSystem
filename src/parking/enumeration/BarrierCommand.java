package parking.enumeration;

public enum BarrierCommand {
    OPEN("열기"), CLOSE("닫기"), HOLD_OPEN("열림 고정"), RESUME_AUTO("자동 모드 복귀");

    private final String label;
    BarrierCommand(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
