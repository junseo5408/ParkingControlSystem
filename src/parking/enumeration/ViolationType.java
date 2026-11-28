package parking.enumeration;

public enum ViolationType {
    DISABLED_ZONE("장애인 구역 위반"), EV_ZONE("전기차 구역 위반"), LONG_STAY("장기 주차"), OTHER("기타");

    private final String label;
    ViolationType(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
