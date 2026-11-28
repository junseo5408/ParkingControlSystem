package parking.vehicle;

/** «entity» 등록 차량. */
public class Vehicle {
    private final String vehicleId;
    private final String vehicleNumber;
    private String userIdentifier;
    private boolean isLightVehicle;
    private boolean isElectricVehicle;

    public Vehicle(String vehicleId, String vehicleNumber, String userIdentifier,
                   boolean isLightVehicle, boolean isElectricVehicle) {
        this.vehicleId = vehicleId;
        this.vehicleNumber = vehicleNumber;
        this.userIdentifier = userIdentifier;
        this.isLightVehicle = isLightVehicle;
        this.isElectricVehicle = isElectricVehicle;
    }

    public String getVehicleId() { return vehicleId; }
    public String getVehicleNumber() { return vehicleNumber; }
    public String getUserIdentifier() { return userIdentifier; }
    public boolean isLightVehicle() { return isLightVehicle; }
    public boolean isElectricVehicle() { return isElectricVehicle; }

    @Override
    public String toString() {
        String kind = (isLightVehicle ? " 경차" : "") + (isElectricVehicle ? " 전기차" : "");
        return String.format("%s  %s  이용자:%s%s", vehicleId, vehicleNumber, userIdentifier, kind);
    }
}
