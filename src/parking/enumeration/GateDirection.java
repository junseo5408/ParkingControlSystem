package parking.enumeration;

public enum GateDirection {
    ENTRY("입구"), EXIT("출구");

    private final String label;
    GateDirection(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
