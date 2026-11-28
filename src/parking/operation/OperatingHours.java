package parking.operation;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** «entity» 요일별 운영 시간. 시작과 종료가 같으면 24시간 운영. (DayOfWeek는 java.time 열거형 사용) */
public class OperatingHours {
    private final DayOfWeek dayOfWeek;
    private final LocalTime openingTime;
    private final LocalTime closingTime;

    public OperatingHours(DayOfWeek dayOfWeek, LocalTime openingTime, LocalTime closingTime) {
        this.dayOfWeek = dayOfWeek;
        this.openingTime = openingTime;
        this.closingTime = closingTime;
    }

    public boolean isOpenAt(LocalTime t) {
        if (openingTime.equals(closingTime)) return true;
        return !t.isBefore(openingTime) && t.isBefore(closingTime);
    }

    public DayOfWeek getDayOfWeek() { return dayOfWeek; }

    @Override
    public String toString() {
        return dayOfWeek + "  " + (openingTime.equals(closingTime) ? "24시간" : openingTime + " ~ " + closingTime);
    }
}
