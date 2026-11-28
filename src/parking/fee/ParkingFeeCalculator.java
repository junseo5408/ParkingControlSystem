package parking.fee;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import parking.access.ParkingSession;
import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.enumeration.EntryVehicleCategory;
import parking.infra.DataStore;
import parking.vehicle.Vehicle;

/**
 * «business logic» 요금 계산과 요금 정책 유효성 검증.
 * 유스케이스: 요금 정산(계산 부분), 주차 요금 정책 관리
 */
public class ParkingFeeCalculator {

    public record FeeResult(long minutes, int amount, String basis) { }

    private final DataStore store;

    public ParkingFeeCalculator(DataStore store) { this.store = store; }

    // ── 요금 계산 ──
    public FeeResult calculate(ParkingSession s, Optional<Vehicle> vehicle, LocalDateTime now) {
        LocalDateTime end = s.getExitTime() != null ? s.getExitTime() : now;
        long seconds = Duration.between(s.getEntryTime(), end).getSeconds();
        if (seconds < 0) throw new BusinessException("입차 시각이 비정상입니다. 관리자 확인이 필요합니다.");   // 2a
        long minutes = (seconds + 59) / 60;
        if (s.getEntryCategory() == EntryVehicleCategory.REGULAR_PASS)
            return new FeeResult(minutes, 0, "정기권 차량 (요금 없음)");
        ParkingFeePolicy p = policyAt(s.getEntryTime());
        if (minutes <= p.getFreeParkingMinutes())
            return new FeeResult(minutes, 0, "무료 주차 시간(" + p.getFreeParkingMinutes() + "분) 이내");      // 3a

        long days = minutes / 1440, rem = minutes % 1440;
        long fee = days * p.getMaximumFee() + Math.min(dayFee(rem, p), p.getMaximumFee());
        int discount = discountPercent(p, vehicle);
        long finalFee = (fee * (100 - discount) / 100) / 10 * 10;
        String basis = String.format("주차 %d분, 기본 %,d원(첫 %d분) + %d분 단위 %,d원, 하루 최대 %,d원%s → %,d원",
                minutes, p.getBaseFee(), p.getBillingUnitMinutes(), p.getBillingUnitMinutes(), unitFee(p),
                p.getMaximumFee(), discount > 0 ? ", 할인 " + discount + "%" : "", finalFee);
        return new FeeResult(minutes, (int) finalFee, basis);
    }

    private long dayFee(long minutes, ParkingFeePolicy p) {
        if (minutes == 0) return 0;
        long units = (minutes + p.getBillingUnitMinutes() - 1) / p.getBillingUnitMinutes();
        return p.getBaseFee() + (units - 1) * unitFee(p);
    }

    private int unitFee(ParkingFeePolicy p) {
        return p.getAdditionalHourlyFee() * p.getBillingUnitMinutes() / 60;
    }

    private int discountPercent(ParkingFeePolicy p, Optional<Vehicle> v) {
        if (v.isEmpty() || p.getDiscountCondition().isBlank()) return 0;
        int best = 0;
        for (String item : p.getDiscountCondition().split(",")) {
            String[] kv = item.trim().split(":");
            int pct = Integer.parseInt(kv[1].trim());
            boolean match = (kv[0].trim().equals("LIGHT") && v.get().isLightVehicle())
                    || (kv[0].trim().equals("EV") && v.get().isElectricVehicle());
            if (match) best = Math.max(best, pct);
        }
        return best;
    }

    // ── 요금 정책 관리 ──
    public ParkingFeePolicy policyAt(LocalDateTime t) {
        return store.feePolicies.stream().filter(p -> !p.getEffectiveFrom().isAfter(t))
                .max(Comparator.comparing(ParkingFeePolicy::getEffectiveFrom))
                .orElseThrow(() -> new BusinessException("적용할 요금 정책이 없습니다."));
    }

    public List<ParkingFeePolicy> policies() { return List.copyOf(store.feePolicies); }

    public ParkingFeePolicy addPolicy(int base, int hourly, int freeMin, int unitMin, String discount, int max, LocalDateTime from) {
        if (base < 0 || hourly < 0 || freeMin < 0 || max < 0) throw new BusinessException("요금과 시간에 음수를 입력할 수 없습니다."); // 6a
        if (unitMin <= 0) throw new BusinessException("과금 단위 시간은 1분 이상이어야 합니다.");
        if (max < base) throw new BusinessException("하루 최대 요금이 기본요금보다 작습니다.");
        if (!discount.isBlank() && !discount.matches("(LIGHT|EV):\\d{1,2}(,(LIGHT|EV):\\d{1,2})*"))
            throw new BusinessException("할인 조건 형식이 올바르지 않습니다. 예) LIGHT:50,EV:30");
        if (store.feePolicies.stream().anyMatch(p -> p.getEffectiveFrom().equals(from)))
            throw new BusinessException("같은 적용 시각의 요금 정책이 이미 있습니다.");                          // 6b
        ParkingFeePolicy p = new ParkingFeePolicy(IdGenerator.next("FP"), base, hourly, freeMin, unitMin, discount, max, from);
        store.feePolicies.add(p);
        EventLog.log("FEE", "요금 정책 등록 " + p.getPolicyId());
        return p;
    }
}
