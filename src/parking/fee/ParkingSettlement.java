package parking.fee;

import java.time.LocalDateTime;

import parking.enumeration.SettlementStatus;

/**
 * «entity» 주차 건의 정산 상태.
 * 연관: ParkingSession 1 — 0..1 ParkingSettlement, ParkingSettlement 0..* — 1 ParkingFeePolicy
 * paidAmount는 승인된 Payment 금액의 합으로 PaymentControl이 맞춰 둔다.
 */
public class ParkingSettlement {
    private final String settlementId;
    private SettlementStatus status = SettlementStatus.UNPAID;
    private LocalDateTime referenceTime;
    private int paidAmount;
    private LocalDateTime exitGraceDeadline;
    private final ParkingFeePolicy appliedPolicy;

    public ParkingSettlement(String settlementId, ParkingFeePolicy appliedPolicy) {
        this.settlementId = settlementId;
        this.appliedPolicy = appliedPolicy;
    }

    public void markPaid(int totalPaid, LocalDateTime at, LocalDateTime graceDeadline) {
        this.paidAmount = totalPaid;
        this.referenceTime = at;
        this.exitGraceDeadline = graceDeadline;
        this.status = SettlementStatus.PAID;
    }

    public String getSettlementId() { return settlementId; }
    public SettlementStatus getStatus() { return status; }
    public void setStatus(SettlementStatus s) { this.status = s; }
    public LocalDateTime getReferenceTime() { return referenceTime; }
    public int getPaidAmount() { return paidAmount; }
    public LocalDateTime getExitGraceDeadline() { return exitGraceDeadline; }
    public ParkingFeePolicy getAppliedPolicy() { return appliedPolicy; }
}
