package parking.enumeration;

public enum AccessPermissionStatus {
    ACTIVE("유효"), SUSPENDED("중지"), EXPIRED("만료"), RELEASED("해제");

    private final String label;
    AccessPermissionStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
