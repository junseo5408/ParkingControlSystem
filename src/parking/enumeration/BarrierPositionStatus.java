package parking.enumeration;

public enum BarrierPositionStatus {
    OPEN("열림"), CLOSED("닫힘");

    private final String label;
    BarrierPositionStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
