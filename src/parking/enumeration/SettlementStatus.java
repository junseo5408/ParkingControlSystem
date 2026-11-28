package parking.enumeration;

public enum SettlementStatus {
    UNPAID("미정산"), PAID("정산 완료"), GRACE_EXPIRED("유예 시간 초과");

    private final String label;
    SettlementStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
