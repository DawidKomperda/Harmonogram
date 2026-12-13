package pl.uczelnia.harmonogram.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    @Test
    void solverHonorsAnEditedMonthlyEmployeeQuota() {
        ScheduleService service = new ScheduleService(
                new EmployeeRepository(tempDir.resolve("employees.json")));
        YearMonth month = YearMonth.of(2026, 12);
        Employee employee = new Employee("1", "Jan Kowalski",
                Employee.ContractType.FULL_TIME, Employee.ShiftPreference.BOTH,
                Employee.WeeklyMode.BOTH, Set.of(), Set.of(),
                true, false, false, false);
        Map<LocalDate, DailyShiftDemand> demands = ShiftDemandRepository.defaultsForMonth(month);
        demands.replaceAll((date, demand) -> new DailyShiftDemand(0, 0));
        demands.put(month.atDay(1), new DailyShiftDemand(1, 0));
        MonthlyShiftQuotas quotas = new MonthlyShiftQuotas();
        quotas.getEmployeeTypeTargets().put(Employee.ContractType.FULL_TIME, 1);
        Schedule problem = service.createProblem(month, List.of(employee), demands, quotas);

        Schedule result = service.solve(problem);

        assertEquals(0, result.getScore().hardScore());
        assertEquals(employee, result.getShifts().getFirst().getEmployee());
    }

    @Test
    void contractorDefaultTargetIsFourteenButDoesNotLimitMonthlyAssignments() {
        ScheduleService service = new ScheduleService(
                new EmployeeRepository(tempDir.resolve("employees.json")));
        YearMonth month = YearMonth.of(2026, 12);
        Employee contractor = new Employee("8", "Jan Kowalski",
                Employee.ContractType.CONTRACTOR, Employee.ShiftPreference.BOTH,
                Employee.WeeklyMode.BOTH, Set.of(), Set.of(),
                true, false, false, false);
        Map<LocalDate, DailyShiftDemand> demands = ShiftDemandRepository.defaultsForMonth(month);
        demands.replaceAll((date, demand) -> new DailyShiftDemand(0, 0));
        for (int day = 1; day <= 29; day += 2) {
            demands.put(month.atDay(day), new DailyShiftDemand(1, 0));
        }
        MonthlyShiftQuotas quotas = new MonthlyShiftQuotas();
        quotas.ensureContractorDefaults(List.of(contractor));

        Schedule result = service.solve(service.createProblem(
                month, List.of(contractor), demands, quotas));

        assertEquals(14, quotas.targetFor(contractor));
        assertEquals(0, result.getScore().hardScore());
        assertEquals(contractor, result.getShifts().getFirst().getEmployee());
        assertEquals(15, result.getShifts().stream()
                .filter(shift -> contractor.equals(shift.getEmployee()))
                .count());
        assertEquals(-1, result.getScore().softScore());
    }

    private long countShifts(Schedule schedule, LocalDate date, Shift.ShiftType shiftType) {
        return schedule.getShifts().stream()
                .filter(shift -> shift.getDate().equals(date))
                .filter(shift -> shift.getShiftType() == shiftType)
                .count();
    }
}
