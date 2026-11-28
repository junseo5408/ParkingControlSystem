package parking.history;

import java.time.LocalDateTime;

import parking.common.SimClock;

/** «entity» 주차장 운영 통계 보고서. */
public class ParkingReport {
    private final String reportId;
    private final LocalDateTime periodStart;
    private final LocalDateTime periodEnd;
    private final int totalEntryCount;
    private final int totalExitCount;
    private final double averageParkingMinutes;
    private final double occupancyRate;          // 주차면 이용률 (0~1)
    private final int totalPaidAmount;

    public ParkingReport(String reportId, LocalDateTime periodStart, LocalDateTime periodEnd, int totalEntryCount,
                         int totalExitCount, double averageParkingMinutes, double occupancyRate, int totalPaidAmount) {
        this.reportId = reportId;
        this.periodStart = periodStart;
        this.periodEnd = periodEnd;
        this.totalEntryCount = totalEntryCount;
        this.totalExitCount = totalExitCount;
        this.averageParkingMinutes = averageParkingMinutes;
        this.occupancyRate = occupancyRate;
        this.totalPaidAmount = totalPaidAmount;
    }

    public String getReportId() { return reportId; }

    /** 표 형태 텍스트 (화면과 보고서 파일이 같이 쓴다). */
    public String toText() {
        return String.join(System.lineSeparator(),
                "주차장 운영 통계 보고서 " + reportId,
                "기간        : " + SimClock.format(periodStart) + " ~ " + SimClock.format(periodEnd),
                "총 입차      : " + totalEntryCount + " 대",
                "총 출차      : " + totalExitCount + " 대",
                String.format("평균 주차 시간: %.1f 분", averageParkingMinutes),
                String.format("주차면 이용률 : %.1f %%  %s", occupancyRate * 100, bar(occupancyRate)),
                String.format("결제 완료 금액: %,d 원", totalPaidAmount));
    }

    private static String bar(double rate) {
        int n = (int) Math.round(Math.min(1, rate) * 20);
        return "[" + "#".repeat(n) + ".".repeat(20 - n) + "]";
    }
}
