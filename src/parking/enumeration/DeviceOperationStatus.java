package parking.enumeration;

public enum DeviceOperationStatus {
    NORMAL("정상"), FAULT("고장"), MAINTENANCE("점검 중");

    private final String label;
    DeviceOperationStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
