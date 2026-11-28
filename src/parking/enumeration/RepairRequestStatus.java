package parking.enumeration;

public enum RepairRequestStatus {
    WAITING("처리 대기"), IN_PROGRESS("처리 중"), COMPLETED("완료");

    private final String label;
    RepairRequestStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
