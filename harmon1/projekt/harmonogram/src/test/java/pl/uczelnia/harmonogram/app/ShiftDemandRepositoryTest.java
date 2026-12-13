package pl.uczelnia.harmonogram.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.uczelnia.harmonogram.domain.DailyShiftDemand;

class ShiftDemandRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void missingMonthUsesDefaultDemandForEveryDate() throws IOException {
        ShiftDemandRepository repository =
                new ShiftDemandRepository(tempDir.resolve("shift-demands.json"));
        YearMonth month = YearMonth.of(2026, 2);

        Map<LocalDate, DailyShiftDemand> demands = repository.load(month);

        assertEquals(28, demands.size());
        assertEquals(new DailyShiftDemand(3, 2), demands.get(month.atDay(1)));
        assertEquals(new DailyShiftDemand(3, 2), demands.get(month.atDay(28)));
    }

    @Test
    void savesIndependentDemandValuesForEachMonth() throws IOException {
        ShiftDemandRepository repository =
                new ShiftDemandRepository(tempDir.resolve("shift-demands.json"));
        YearMonth firstMonth = YearMonth.of(2026, 2);
        YearMonth secondMonth = YearMonth.of(2026, 3);
        Map<LocalDate, DailyShiftDemand> firstMonthDemands =
                repository.load(firstMonth);
        firstMonthDemands.put(firstMonth.atDay(3), new DailyShiftDemand(1, 4));
        repository.save(firstMonth, firstMonthDemands);

        Map<LocalDate, DailyShiftDemand> secondMonthDemands =
                repository.load(secondMonth);
        secondMonthDemands.put(secondMonth.atDay(3), new DailyShiftDemand(5, 0));
        repository.save(secondMonth, secondMonthDemands);

        assertEquals(new DailyShiftDemand(1, 4),
                repository.load(firstMonth).get(firstMonth.atDay(3)));
        assertEquals(new DailyShiftDemand(5, 0),
                repository.load(secondMonth).get(secondMonth.atDay(3)));
    }

    @Test
    void rejectsNegativeDemandCounts() {
        assertThrows(IllegalArgumentException.class, () -> new DailyShiftDemand(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> new DailyShiftDemand(3, -1));
    }
}
