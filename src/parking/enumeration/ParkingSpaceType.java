package parking.enumeration;

public enum ParkingSpaceType {
    GENERAL("일반"), DISABLED("장애인"), EV("전기차"), LIGHT_VEHICLE("경차");

    private final String label;
    ParkingSpaceType(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
