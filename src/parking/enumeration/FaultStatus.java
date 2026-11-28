package parking.enumeration;

public enum FaultStatus {
    DETECTED("감지"), ALERTED("알림 완료"), RESOLVED("복구");

    private final String label;
    FaultStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
