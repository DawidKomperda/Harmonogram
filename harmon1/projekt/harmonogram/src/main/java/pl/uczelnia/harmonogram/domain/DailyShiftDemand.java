package pl.uczelnia.harmonogram.domain;

public record DailyShiftDemand(int dayCount, int nightCount) {

    public static final int DEFAULT_DAY_COUNT = 3;
    public static final int DEFAULT_NIGHT_COUNT = 2;

    public DailyShiftDemand {
        if (dayCount < 0 || nightCount < 0) {
            throw new IllegalArgumentException("Liczba zmian nie może być ujemna.");
        }
    }

    public static DailyShiftDemand defaults() {
        return new DailyShiftDemand(DEFAULT_DAY_COUNT, DEFAULT_NIGHT_COUNT);
    }

    public int countFor(Shift.ShiftType shiftType) {
        return switch (shiftType) {
            case DAY -> dayCount;
            case NIGHT -> nightCount;
        };
    }

    public DailyShiftDemand withCount(Shift.ShiftType shiftType, int count) {
        return switch (shiftType) {
            case DAY -> new DailyShiftDemand(count, nightCount);
            case NIGHT -> new DailyShiftDemand(dayCount, count);
        };
    }
}
