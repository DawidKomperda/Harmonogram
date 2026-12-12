package pl.uczelnia.harmonogram.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;

class ScheduleServiceTest {

    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void createsMonthlyShiftsUsingOverridesAndDefaults() {
        ScheduleService service = new ScheduleService(
                new EmployeeRepository(tempDir.resolve("employees.json")));
        YearMonth month = YearMonth.of(2024, 2);
        LocalDate overriddenDate = month.atDay(1);
        List<Employee> employees = new ArrayList<>();

        Schedule problem = service.createProblem(month, Map.of(overriddenDate, 1),
                Map.of(overriddenDate, 0), employees);

        assertEquals(141, problem.getShifts().size());
        assertEquals(1, countShifts(problem, overriddenDate, Shift.ShiftType.DAY));
        assertEquals(0, countShifts(problem, overriddenDate, Shift.ShiftType.NIGHT));
        assertEquals(3, countShifts(problem, month.atDay(2), Shift.ShiftType.DAY));
        assertEquals(2, countShifts(problem, month.atDay(2), Shift.ShiftType.NIGHT));
        assertNotSame(employees, problem.getEmployees());
    }

    private long countShifts(Schedule schedule, LocalDate date, Shift.ShiftType shiftType) {
        return schedule.getShifts().stream()
                .filter(shift -> shift.getDate().equals(date))
                .filter(shift -> shift.getShiftType() == shiftType)
                .count();
    }
}
