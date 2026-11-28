package parking.enumeration;

public enum PaymentStatus {
    REQUESTED("요청"), APPROVED("승인"), FAILED("실패"), PENDING("미확정");

    private final String label;
    PaymentStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
