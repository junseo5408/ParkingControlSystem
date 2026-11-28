package parking.enumeration;

public enum AccessPermissionType {
    REGULAR("정기 이용"), TEMPORARY("임시 방문"), RESTRICTED("출입 제한");

    private final String label;
    AccessPermissionType(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
