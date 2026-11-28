package parking.fee;

import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.enumeration.PaymentStatus;

/**
 * «proxy» 외부 결제 시스템 중계.
 * 과제에서는 가상 결제로 대체한다: 카드 토큰이 "fail"이면 실패, "pending"이면 결과 미확정, 그 외는 승인.
 */
public class PaymentProxy {

    public record PaymentResult(PaymentStatus status, String transactionId, int approvedAmount) { }

    public PaymentResult requestPayment(Payment payment, String cardToken) {
        EventLog.log("PAY", "외부 결제 요청 " + payment.getRequestId() + " " + payment.getRequestedAmount() + "원");
        return switch (cardToken.toLowerCase()) {
            case "fail" -> new PaymentResult(PaymentStatus.FAILED, null, 0);
            case "pending" -> new PaymentResult(PaymentStatus.PENDING, null, 0);
            default -> new PaymentResult(PaymentStatus.APPROVED, IdGenerator.next("TX"), payment.getRequestedAmount());
        };
    }
}
