package parking.enumeration;

public enum ConnectionStatus {
    ONLINE("연결"), NO_RESPONSE("응답 없음"), OFFLINE("연결 끊김");

    private final String label;
    ConnectionStatus(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
