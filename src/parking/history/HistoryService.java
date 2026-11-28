package parking.history;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import parking.access.LicensePlateRecognizer;
import parking.access.ParkingSession;
import parking.common.BusinessException;
import parking.common.EventLog;
import parking.common.IdGenerator;
import parking.common.SimClock;
import parking.enumeration.ParkingSessionStatus;
import parking.enumeration.PaymentStatus;
import parking.enumeration.ViolationType;
import parking.fee.Payment;
import parking.infra.DataStore;
import parking.operation.AdminAccount;
import parking.operation.ParkingViolation;
import parking.space.ParkingLot;

/**
 * «business logic» 이력 검색, 기록 정정, 통계 산출 (+ 주차 위반 등록, 장기 주차 조회).
 * 유스케이스: 입·출차 이력 조회, 입·출차 기록 오류 정정, 운영 통계 및 보고서 생성, 주차 위반 내역 등록, 장기 주차 차량 조회
 */
public class HistoryService {
    public static final List<String> CORRECTABLE_FIELDS = List.of("입차 시각", "출차 시각", "차량번호");

    private final DataStore store;
    private final ParkingLot lot;

    public HistoryService(DataStore store, ParkingLot lot) {
        this.store = store;
        this.lot = lot;
    }

    // ── 입·출차 이력 조회 ──
    public List<ParkingSession> search(String plate, LocalDateTime from, LocalDateTime to, ParkingSessionStatus status) {
        if (from != null && to != null && from.isAfter(to))
            throw new BusinessException("조회 시작일이 종료일보다 늦습니다.");                              // 4a
        return store.sessions.stream()
                .filter(s -> plate == null || plate.isBlank() || s.getVehicleNumber().contains(plate))
                .filter(s -> from == null || !s.getEntryTime().isBefore(from))
                .filter(s -> to == null || !s.getEntryTime().isAfter(to))
                .filter(s -> status == null || s.getStatus() == status)
                .sorted(Comparator.comparing(ParkingSession::getEntryTime).reversed())
                .toList();
    }

    // ── 입·출차 기록 오류 정정 ──
    public CorrectionHistory correct(ParkingSession s, String field, String newValue, String reason, AdminAccount admin) {
        if (reason == null || reason.isBlank() || newValue == null || newValue.isBlank())
            throw new BusinessException("정정 사유와 수정 값을 입력하세요.");                               // 5a
        String before;
        switch (field) {
            case "입차 시각", "출차 시각" -> {
                if (s.getPayments().stream().anyMatch(p -> p.getStatus() == PaymentStatus.APPROVED))
                    throw new BusinessException("결제가 완료된 기록의 요금에 영향을 주는 수정입니다. 별도 정산 확인이 필요합니다."); // 6b
                LocalDateTime t = parseTime(newValue);
                LocalDateTime entry = field.equals("입차 시각") ? t : s.getEntryTime();
                LocalDateTime exit = field.equals("출차 시각") ? t : s.getExitTime();
                if (field.equals("출차 시각") && s.getStatus() != ParkingSessionStatus.EXITED)
                    throw new BusinessException("출차하지 않은 기록의 출차 시각은 정정할 수 없습니다.");
                if (exit != null && exit.isBefore(entry))
                    throw new BusinessException("출차 시각이 입차 시각보다 빠릅니다.");                     // 6a
                ensureNoOverlap(s, s.getVehicleNumber(), entry, exit);
                before = SimClock.format(field.equals("입차 시각") ? s.getEntryTime() : s.getExitTime());
                if (field.equals("입차 시각")) s.setEntryTime(t); else s.setExitTime(t);
            }
            case "차량번호" -> {
                String plate = newValue.trim();
                if (!LicensePlateRecognizer.isValidFormat(plate)) throw new BusinessException("차량번호 형식이 올바르지 않습니다.");
                if (s.isActive() && store.activeSession(plate).isPresent())
                    throw new BusinessException("같은 차량번호로 주차 중인 다른 기록이 있습니다.");
                ensureNoOverlap(s, plate, s.getEntryTime(), s.getExitTime());
                before = s.getVehicleNumber();
                s.setVehicleNumber(plate);
            }
            default -> throw new BusinessException("정정할 수 없는 항목입니다.");
        }
        CorrectionHistory h = new CorrectionHistory(IdGenerator.next("CH"), SimClock.now(), admin.getLoginId(), field,
                before, newValue.trim(), reason, s);
        store.corrections.add(h);
        EventLog.log("HISTORY", "기록 정정 " + s.getSessionId() + " " + field + " " + before + " → " + newValue);
        return h;
    }

    private void ensureNoOverlap(ParkingSession self, String plate, LocalDateTime entry, LocalDateTime exit) {
        LocalDateTime end = exit == null ? LocalDateTime.MAX : exit;
        boolean conflict = store.sessions.stream().filter(o -> o != self && o.getVehicleNumber().equals(plate)
                        && o.getStatus() != ParkingSessionStatus.CANCELLED)
                .anyMatch(o -> entry.isBefore(o.getExitTime() == null ? LocalDateTime.MAX : o.getExitTime())
                        && o.getEntryTime().isBefore(end));
        if (conflict) throw new BusinessException("같은 차량의 다른 주차 기록과 시간이 겹칩니다.");            // 6a
    }

    public List<CorrectionHistory> corrections() { return List.copyOf(store.corrections); }

    // ── 운영 통계 및 보고서 ──
    public ParkingReport generateReport(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null || !to.isAfter(from)) throw new BusinessException("조회 기간이 유효하지 않습니다."); // 4a
        List<ParkingSession> inPeriod = store.sessions.stream()
                .filter(s -> s.getStatus() != ParkingSessionStatus.CANCELLED)
                .filter(s -> !s.getEntryTime().isBefore(from) && s.getEntryTime().isBefore(to)).toList();
        if (inPeriod.isEmpty()) throw new BusinessException("지정한 기간에 통계를 산출할 데이터가 없습니다.");  // 5a
        int exits = (int) store.sessions.stream().filter(s -> s.getExitTime() != null
                && !s.getExitTime().isBefore(from) && s.getExitTime().isBefore(to)).count();
        double avg = inPeriod.stream().filter(s -> s.getExitTime() != null)
                .mapToLong(s -> s.durationMinutes(SimClock.now())).average().orElse(0);
        // 주차면 이용률 = 기간 안의 주차 시간 합 / (운영 정원 × 기간 길이)
        long periodMin = Duration.between(from, to).toMinutes();
        long usedMin = store.sessions.stream().filter(s -> s.getStatus() != ParkingSessionStatus.CANCELLED)
                .mapToLong(s -> overlapMinutes(s, from, to)).sum();
        double rate = (double) usedMin / Math.max(1, (long) lot.getOperatingCapacity() * periodMin);
        int paid = inPeriod.stream().flatMap(s -> s.getPayments().stream())
                .filter(p -> p.getStatus() == PaymentStatus.APPROVED).mapToInt(Payment::getPaymentAmount).sum();
        ParkingReport r = new ParkingReport(IdGenerator.next("RPT"), from, to, inPeriod.size(), exits, avg, rate, paid);
        store.reports.add(r);
        return r;
    }

    private long overlapMinutes(ParkingSession s, LocalDateTime from, LocalDateTime to) {
        LocalDateTime start = s.getEntryTime().isAfter(from) ? s.getEntryTime() : from;
        LocalDateTime endRaw = s.getExitTime() != null ? s.getExitTime() : SimClock.now();
        LocalDateTime end = endRaw.isBefore(to) ? endRaw : to;
        return Math.max(0, Duration.between(start, end).toMinutes());
    }

    public Path writeReportFile(ParkingReport r) {
        try {
            Path p = Path.of("reports", r.getReportId() + ".txt");
            Files.createDirectories(p.getParent());
            Files.writeString(p, r.toText(), StandardCharsets.UTF_8);
            return p.toAbsolutePath();
        } catch (IOException e) {
            throw new BusinessException("보고서 파일 생성에 실패했습니다: " + e.getMessage());                 // 8a
        }
    }

    // ── 주차 위반 내역 등록 ──
    public ParkingViolation registerViolation(String plate, ViolationType type, String location, LocalDateTime at,
                                              String description, AdminAccount admin) {
        if (plate.isBlank() || type == null || location.isBlank() || at == null)
            throw new BusinessException("차량번호, 위반 유형, 위치, 발생 시각은 필수입니다.");                  // 6a
        if (store.violations.stream().anyMatch(v -> v.getVehicleNumber().equals(plate)
                && v.getViolationType() == type && v.getOccurredAt().equals(at)))
            throw new BusinessException("이미 등록된 위반 내역입니다.");                                   // 6b
        ParkingViolation v = new ParkingViolation(IdGenerator.next("PV"), plate, type, location, at, description, admin);
        store.violations.add(v);
        EventLog.log("OPS", "주차 위반 등록 " + plate + " " + type);
        return v;
    }

    public List<ParkingViolation> violations() { return List.copyOf(store.violations); }

    // ── 장기 주차 차량 조회 ──
    public List<ParkingSession> findLongStay(LocalDateTime now) {
        return store.sessions.stream().filter(ParkingSession::isActive)
                .filter(s -> s.durationMinutes(now) > lot.getLongStayThresholdMinutes())
                .sorted(Comparator.comparing(ParkingSession::getEntryTime)).toList();
    }

    public long activeCount() { return store.sessions.stream().filter(ParkingSession::isActive).count(); }

    private static LocalDateTime parseTime(String s) {
        try {
            return LocalDateTime.parse(s.trim().replace(' ', 'T'));
        } catch (Exception e) {
            throw new BusinessException("시각 형식이 올바르지 않습니다. 예) 2026-11-27 09:00");
        }
    }
}
