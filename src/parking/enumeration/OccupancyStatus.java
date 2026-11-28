package parking.enumeration;

public enum OccupancyStatus {
    VACANT("비어 있음"), OCCUPIED("점유"), UNKNOWN("확인 불가");

    private final String label;
    OccupancyStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
