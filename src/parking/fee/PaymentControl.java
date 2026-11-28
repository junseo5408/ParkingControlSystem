package parking.fee;

import java.time.Duration;
import java.time.LocalDateTime;

import parking.access.ParkingSession;
import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.enumeration.PaymentStatus;
import parking.enumeration.SettlementStatus;
import parking.infra.DataStore;
import parking.vehicle.VehicleAccessService;

/**
 * «coordinator» 결제 흐름 조정과 결제 결과 검증.
 * 유스케이스: 요금 정산 (출차 처리의 «extend», 확장 지점: 정산 확인)
 */
public class PaymentControl {
    public static final Duration EXIT_GRACE = Duration.ofMinutes(15);

    /** 요금 조회 결과. outstanding = 지금 더 내야 할 금액. */
    public record Quote(ParkingSession session, ParkingFeeCalculator.FeeResult fee, int paid, int outstanding) { }

    private final DataStore store;
    private final ParkingFeeCalculator calculator;
    private final PaymentProxy proxy;
    private final VehicleAccessService vehicles;

    public PaymentControl(DataStore store, ParkingFeeCalculator calculator, PaymentProxy proxy, VehicleAccessService vehicles) {
        this.store = store;
        this.calculator = calculator;
        this.proxy = proxy;
        this.vehicles = vehicles;
    }

    public Quote quote(String plate, LocalDateTime now) {
        ParkingSession s = store.activeSession(plate)
                .orElseThrow(() -> new BusinessException("주차 중인 차량이 없습니다: " + plate));
        return quoteFor(s, now);
    }

    public Quote quoteFor(ParkingSession s, LocalDateTime now) {
        ParkingFeeCalculator.FeeResult fee = calculator.calculate(s, vehicles.findVehicle(s.getVehicleNumber()), now);
        int paid = paidAmount(s);
        ParkingSettlement st = s.getSettlement();
        if (st != null && st.getStatus() == SettlementStatus.PAID && now.isAfter(st.getExitGraceDeadline()))
            st.setStatus(SettlementStatus.GRACE_EXPIRED);                                         // 유예 시간 초과
        int outstanding = (st != null && st.getStatus() == SettlementStatus.PAID) ? 0 : Math.max(0, fee.amount() - paid);
        return new Quote(s, fee, paid, outstanding);
    }

    /** 출차 처리 4단계(정산 확인)에서 사용. */
    public int outstandingAt(ParkingSession s, LocalDateTime now) { return quoteFor(s, now).outstanding(); }

    public Payment pay(String plate, String cardToken, LocalDateTime now) {
        Quote q = quote(plate, now);
        ParkingSession s = q.session();
        if (q.outstanding() <= 0) throw new BusinessException("결제할 금액이 없습니다.");
        if (s.getPayments().stream().anyMatch(p -> p.getStatus() == PaymentStatus.PENDING))
            throw new BusinessException("확인 중인 결제가 있습니다. 중복 결제를 막기 위해 새 결제를 받지 않습니다."); // 3b

        Payment payment = new Payment(IdGenerator.next("PAY"), q.outstanding());
        s.getPayments().add(payment);
        PaymentProxy.PaymentResult r = proxy.requestPayment(payment, cardToken);

        switch (r.status()) {
            case APPROVED -> {
                boolean duplicateTx = s.getPayments().stream().anyMatch(p -> r.transactionId().equals(p.getTransactionId()));
                if (r.approvedAmount() != payment.getRequestedAmount() || duplicateTx) {             // 결과 검증
                    payment.setStatus(PaymentStatus.FAILED);
                    throw new BusinessException("결제 결과 검증에 실패했습니다. 관리자에게 문의하세요.");
                }
                payment.approve(r.transactionId(), r.approvedAmount());
                ParkingSettlement st = s.getSettlement();
                if (st == null) {
                    st = new ParkingSettlement(IdGenerator.next("ST"), calculator.policyAt(s.getEntryTime()));
                    s.setSettlement(st);
                }
                st.markPaid(paidAmount(s), now, now.plus(EXIT_GRACE));
                EventLog.log("PAY", plate + " 결제 승인 " + r.approvedAmount() + "원 (" + r.transactionId() + ")");
                return payment;
            }
            case PENDING -> {
                payment.setStatus(PaymentStatus.PENDING);
                throw new BusinessException("결제 결과를 확인 중입니다. 결제 완료로 처리하지 않았습니다.");
            }
            default -> {
                payment.setStatus(PaymentStatus.FAILED);                                              // 3a 미납 유지
                EventLog.log("PAY", plate + " 결제 실패");
                throw new BusinessException("결제에 실패했습니다. 다시 시도하세요.");
            }
        }
    }

    public int paidAmount(ParkingSession s) {
        return s.getPayments().stream().filter(p -> p.getStatus() == PaymentStatus.APPROVED)
                .mapToInt(Payment::getPaymentAmount).sum();
    }
}
