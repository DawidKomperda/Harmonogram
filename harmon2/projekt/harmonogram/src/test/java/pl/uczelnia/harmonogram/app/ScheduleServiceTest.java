package pl.uczelnia.harmonogram.app;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;

class ScheduleServiceTest {

    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void createsThreeDayAndTwoNightShiftsForEveryDate() {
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

    private long countShifts(Schedule schedule, LocalDate date, Shift.ShiftType shiftType) {
        return schedule.getShifts().stream()
                .filter(shift -> shift.getDate().equals(date))
                .filter(shift -> shift.getShiftType() == shiftType)
                .count();
    }
}
