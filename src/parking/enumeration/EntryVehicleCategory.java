package parking.enumeration;

public enum EntryVehicleCategory {
    GENERAL("일반"), REGULAR_PASS("정기권"), VISITOR("방문"), COMMERCIAL("영업용");

    private final String label;
    EntryVehicleCategory(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
