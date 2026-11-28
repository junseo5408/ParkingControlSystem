package parking.fee;

import parking.enumeration.PaymentStatus;

/** «entity» 결제 요청 한 건. 연관: ParkingSession 1 — 0..* Payment */
public class Payment {
    private final String requestId;
    private String transactionId;
    private final int requestedAmount;
    private int paymentAmount;
    private PaymentStatus status = PaymentStatus.REQUESTED;

    public Payment(String requestId, int requestedAmount) {
        this.requestId = requestId;
        this.requestedAmount = requestedAmount;
    }

    public void approve(String transactionId, int amount) {
        this.transactionId = transactionId;
        this.paymentAmount = amount;
        this.status = PaymentStatus.APPROVED;
    }

    public String getRequestId() { return requestId; }
    public String getTransactionId() { return transactionId; }
    public int getRequestedAmount() { return requestedAmount; }
    public int getPaymentAmount() { return paymentAmount; }
    public PaymentStatus getStatus() { return status; }
    public void setStatus(PaymentStatus s) { this.status = s; }

    @Override
    public String toString() {
        return String.format("%s  %,d원  %s%s", requestId, requestedAmount, status, transactionId == null ? "" : "  거래:" + transactionId);
    }
}
