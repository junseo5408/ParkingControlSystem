package parking.access;

import java.time.LocalDateTime;

/** «entity» 번호판 인식 기록. 연관: 0..* — 0..1 ParkingSession */
public class LicensePlateRecognitionRecord {
    private final String recognitionId;
    private final String vehicleNumber;
    private final LocalDateTime recognizedAt;
    private final String gateIdentifier;
    private final String imagePath;
    private ParkingSession session;

    public LicensePlateRecognitionRecord(String recognitionId, String vehicleNumber, LocalDateTime recognizedAt,
                                         String gateIdentifier, String imagePath) {
        this.recognitionId = recognitionId;
        this.vehicleNumber = vehicleNumber;
        this.recognizedAt = recognizedAt;
        this.gateIdentifier = gateIdentifier;
        this.imagePath = imagePath;
    }

    public String getVehicleNumber() { return vehicleNumber; }
    public String getGateIdentifier() { return gateIdentifier; }
    public ParkingSession getSession() { return session; }
    public void setSession(ParkingSession s) { this.session = s; }
}
