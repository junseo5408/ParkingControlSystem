package parking.enumeration;

/** BarrierControl의 상태. State machine 다이어그램의 상태 이름과 같게 유지한다. */
public enum BarrierControlState {
    IDLE("대기"), OPENING("여는 중"), WAITING_PASSAGE("통과 대기"), CLOSING("닫는 중"),
    HELD_OPEN("열림 고정"), NO_RESPONSE("응답 없음"), FAULT("고장");

    private final String label;
    BarrierControlState(String label) { this.label = label; }
    public String label() { return label; }
    @Override public String toString() { return label; }
}
