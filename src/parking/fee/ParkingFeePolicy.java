package parking.fee;

import java.time.LocalDateTime;

import parking.common.SimClock;

/**
 * «entity» 주차 요금 정책.
 * 요금 = 기본요금(첫 과금 단위) + 이후 과금 단위마다 (시간당 추가요금 × 단위/60), 하루 최대 요금으로 제한.
 * discountCondition 예: "LIGHT:50,EV:30" (경차 50%, 전기차 30% 할인, 여러 개 해당하면 큰 할인 하나만 적용)
 */
public class ParkingFeePolicy {
    private final String policyId;
    private final int baseFee;
    private final int additionalHourlyFee;
    private final int freeParkingMinutes;
    private final int billingUnitMinutes;
    private final String discountCondition;
    private final int maximumFee;
    private final LocalDateTime effectiveFrom;

    public ParkingFeePolicy(String policyId, int baseFee, int additionalHourlyFee, int freeParkingMinutes,
                            int billingUnitMinutes, String discountCondition, int maximumFee, LocalDateTime effectiveFrom) {
        this.policyId = policyId;
        this.baseFee = baseFee;
        this.additionalHourlyFee = additionalHourlyFee;
        this.freeParkingMinutes = freeParkingMinutes;
        this.billingUnitMinutes = billingUnitMinutes;
        this.discountCondition = discountCondition == null ? "" : discountCondition;
        this.maximumFee = maximumFee;
        this.effectiveFrom = effectiveFrom;
    }

    public String getPolicyId() { return policyId; }
    public int getBaseFee() { return baseFee; }
    public int getAdditionalHourlyFee() { return additionalHourlyFee; }
    public int getFreeParkingMinutes() { return freeParkingMinutes; }
    public int getBillingUnitMinutes() { return billingUnitMinutes; }
    public String getDiscountCondition() { return discountCondition; }
    public int getMaximumFee() { return maximumFee; }
    public LocalDateTime getEffectiveFrom() { return effectiveFrom; }

    @Override
    public String toString() {
        return String.format("%s  기본 %,d원(첫 %d분)  추가 %,d원/시간  무료 %d분  하루 최대 %,d원  할인[%s]  적용 %s",
                policyId, baseFee, billingUnitMinutes, additionalHourlyFee, freeParkingMinutes, maximumFee,
                discountCondition.isBlank() ? "없음" : discountCondition, SimClock.format(effectiveFrom));
    }
}
