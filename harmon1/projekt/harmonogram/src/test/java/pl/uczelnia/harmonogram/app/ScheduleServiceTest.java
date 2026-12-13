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
import pl.uczelnia.harmonogram.domain.DailyShiftDemand;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;

class ScheduleServiceTest {

    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void createsDefaultThreeDayAndTwoNightShiftsForEveryDate() {
        ScheduleService service = new ScheduleService(
                new EmployeeRepository(tempDir.resolve("employees.json")));
        YearMonth month = YearMonth.of(2024, 2);
        List<Employee> employees = new ArrayList<>();

        Schedule problem = service.createProblem(month, employees);

        assertEquals(145, problem.getShifts().size());
        assertEquals(3, countShifts(problem, month.atDay(1), Shift.ShiftType.DAY));
        assertEquals(2, countShifts(problem, month.atDay(1), Shift.ShiftType.NIGHT));
        assertEquals(3, countShifts(problem, month.atDay(29), Shift.ShiftType.DAY));
        assertEquals(2, countShifts(problem, month.atDay(29), Shift.ShiftType.NIGHT));
        assertNotSame(employees, problem.getEmployees());
    }

    @Test
    void createsEachDateUsingItsConfiguredDayAndNightDemand() {
        ScheduleService service = new ScheduleService(
                new EmployeeRepository(tempDir.resolve("employees.json")));
        YearMonth month = YearMonth.of(2024, 2);
        Map<LocalDate, DailyShiftDemand> demands =
                ShiftDemandRepository.defaultsForMonth(month);
        demands.put(month.atDay(1), new DailyShiftDemand(4, 1));
        demands.put(month.atDay(29), new DailyShiftDemand(0, 3));

        Schedule problem = service.createProblem(month, List.of(), demands);

        assertEquals(143, problem.getShifts().size());
        assertEquals(4, countShifts(problem, month.atDay(1), Shift.ShiftType.DAY));
        assertEquals(1, countShifts(problem, month.atDay(1), Shift.ShiftType.NIGHT));
        assertEquals(0, countShifts(problem, month.atDay(29), Shift.ShiftType.DAY));
        assertEquals(3, countShifts(problem, month.atDay(29), Shift.ShiftType.NIGHT));
    }

    private long countShifts(Schedule schedule, LocalDate date, Shift.ShiftType shiftType) {
        return schedule.getShifts().stream()
                .filter(shift -> shift.getDate().equals(date))
                .filter(shift -> shift.getShiftType() == shiftType)
                .count();
    }
}
