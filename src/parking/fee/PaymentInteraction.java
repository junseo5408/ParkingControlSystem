package parking.fee;

import parking.access.GateControl;
import parking.common.BusinessException;
import parking.common.SimClock;
import parking.iot.DeviceGateway;
import parking.iot.DeviceMessage;

/**
 * «user interaction» 운전자 요금 조회·결제 화면 (출구 정산 키오스크).
 * 시뮬레이터의 "fee", "pay" 명령이 KIOSK 메시지로 들어온다.
 */
public class PaymentInteraction {
    private final PaymentControl control;
    private final GateControl gateControl;
    private final DeviceGateway gateway;

    public PaymentInteraction(PaymentControl control, GateControl gateControl, DeviceGateway gateway) {
        this.control = control;
        this.gateControl = gateControl;
        this.gateway = gateway;
    }

    /** KIOSK G2 QUOTE 12가3456 / KIOSK G2 PAY 12가3456 card */
    public void handle(DeviceMessage m) {
        String gate = m.target();
        String plate = m.arg(0, "");
        try {
            switch (m.action()) {
                case "QUOTE" -> {
                    PaymentControl.Quote q = control.quote(plate, SimClock.now());
                    gateway.showOnKiosk(gate, String.format("%s  주차 %d분 · 요금 %,d원 · 기납부 %,d원 · 결제할 금액 %,d원 | %s",
                            plate, q.fee().minutes(), q.fee().amount(), q.paid(), q.outstanding(), q.fee().basis()));
                }
                case "PAY" -> {
                    Payment p = control.pay(plate, m.arg(1, "card"), SimClock.now());
                    gateway.showOnKiosk(gate, String.format("%s  결제 완료 %,d원 (거래 %s). %d분 안에 출차하세요.",
                            plate, p.getPaymentAmount(), p.getTransactionId(), PaymentControl.EXIT_GRACE.toMinutes()));
                    gateControl.resumeExitAfterPayment(plate);                   // 출구에서 기다리던 차량이면 출차 계속
                }
                default -> gateway.showOnKiosk(gate, "알 수 없는 요청입니다.");
            }
        } catch (BusinessException e) {
            gateway.showOnKiosk(gate, e.getMessage());
        }
    }
}
