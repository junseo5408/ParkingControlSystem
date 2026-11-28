package parking.enumeration;

public enum AccountStatus {
    ACTIVE("활성"), LOCKED("잠김"), DISABLED("비활성");

    private final String label;
    AccountStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
