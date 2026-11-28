package parking.enumeration;

public enum ParkingSessionStatus {
    PARKED("주차 중"), EXITED("종료"), CANCELLED("입차 취소");

    private final String label;
    ParkingSessionStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
