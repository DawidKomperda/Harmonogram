package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ai.timefold.solver.core.api.solver.Solver;
import ai.timefold.solver.core.api.solver.SolverFactory;
import ai.timefold.solver.core.config.solver.EnvironmentMode;
import ai.timefold.solver.core.config.solver.SolverConfig;
import ai.timefold.solver.core.config.solver.termination.TerminationConfig;
import pl.uczelnia.harmonogram.domain.DailyShiftDemand;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.ManualDayOff;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;
import pl.uczelnia.harmonogram.domain.ShiftQuota;
import pl.uczelnia.harmonogram.solver.HarmonogramConstraintProvider;

/**
 * Owns schedule creation and optimization so the JavaFX layer does not depend on solver details.
 */
final class ScheduleService {

    private final EmployeeRepository employeeRepository;

    ScheduleService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    /**
     * Creates an unassigned monthly schedule using the employees persisted by the application.
     */
    Schedule createProblem(YearMonth month) {
        List<Employee> employees;
        try {
            employees = employeeRepository.load();
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Nie udało się wczytać pracowników z katalogu data pakietu harmonogram.",
                    exception);
        }
        return createProblem(month, employees);
    }

    /** Creates a schedule using the default three day shifts and two night shifts per date. */
    Schedule createProblem(YearMonth month, List<Employee> employees) {
        return createProblem(month, employees, ShiftDemandRepository.defaultsForMonth(month));
    }

    /**
     * Creates unassigned shift slots using the staffing demand configured for each date.
     */
    Schedule createProblem(YearMonth month, List<Employee> employees,
                            Map<LocalDate, DailyShiftDemand> demands) {
        return createProblem(month, employees, demands, new MonthlyShiftQuotas());
    }

    Schedule createProblem(YearMonth month, List<Employee> employees,
                           Map<LocalDate, DailyShiftDemand> demands,
                           MonthlyShiftQuotas monthlyShiftQuotas) {
        List<Shift> shifts = new ArrayList<>();
        int shiftId = 1;

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            DailyShiftDemand demand = demands.get(date);
            if (demand == null) {
                throw new IllegalArgumentException(
                        "Brak zapotrzebowania na zmiany dla daty " + date + ".");
            }

            for (int index = 0; index < demand.dayCount(); index++) {
                shifts.add(new Shift("S" + shiftId++, date, Shift.ShiftType.DAY, null, false));
            }
            for (int index = 0; index < demand.nightCount(); index++) {
                shifts.add(new Shift("S" + shiftId++, date, Shift.ShiftType.NIGHT, null, false));
            }
        }

        System.out.println("Wygenerowano " + shifts.size() + " zmian do obsadzenia w miesiącu.");
        // A separate list prevents solver-side solution changes from mutating the employee editor's
        // shared source list.
        List<Employee> scheduleEmployees = new ArrayList<>(employees);
        List<ShiftQuota> shiftQuotas = new ArrayList<>();
        for (Employee employee : scheduleEmployees) {
            Integer targetCount = monthlyShiftQuotas.targetFor(employee);
            if (targetCount != null) {
                shiftQuotas.add(new ShiftQuota(employee, targetCount));
            }
        }
        return new Schedule(scheduleEmployees, shifts, new ArrayList<>(), shiftQuotas, null);
    }

    /**
     * Converts saved manual cell states into solver inputs before optimization starts.
     * D/N states pin a matching shift to its employee; OFF states become hard day-off facts.
     */
    void applySavedStates(Schedule problem, YearMonth month, java.util.Map<String, String> states) {
        List<ManualDayOff> manualDaysOff = new ArrayList<>();

        for (Employee employee : problem.getEmployees()) {
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                String state = states.get(employee.getId() + "|" + date);
                if (state == null || state.isEmpty()) {
                    continue;
                }

                if ("OFF".equals(state)) {
                    if (!hasPresetDayOff(employee, date)) {
                        manualDaysOff.add(new ManualDayOff(employee, date));
                    }
                    continue;
                }

                Shift.ShiftType shiftType = switch (state) {
                    case "D" -> Shift.ShiftType.DAY;
                    case "N" -> Shift.ShiftType.NIGHT;
                    default -> throw new IllegalArgumentException(
                            "Nieznany zapisany stan grafiku: " + state);
                };

                // Preset ma pierwszeństwo przed ewentualnym, starszym ręcznym D/N.
                if (hasPresetDayOff(employee, date)) {
                    continue;
                }

                Shift matchingShift = problem.getShifts().stream()
                        .filter(shift -> shift.getDate().equals(date))
                        .filter(shift -> shift.getShiftType() == shiftType)
                        .filter(shift -> shift.getEmployee() == null)
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Nie można zachować ręcznego przypisania "
                                        + employee.getFullName() + " na " + date
                                        + ": brak wolnej zmiany typu " + state + "."));
                matchingShift.setEmployee(employee);
                matchingShift.setPinned(true);
            }
        }

        problem.setManualDaysOff(manualDaysOff);
    }

    private boolean hasPresetDayOff(Employee employee, LocalDate date) {
        return employee.getPresetDaysOff() != null
                && employee.getPresetDaysOff().stream()
                        .anyMatch(preset -> preset != null
                                && preset.getDayOfWeek() == date.getDayOfWeek());
    }

    /**
     * Runs Timefold against the supplied problem and returns its best schedule.
     */
    Schedule solve(Schedule problem) {
        // Full assertions favor correctness diagnostics over runtime performance for this app.
        SolverConfig solverConfig = new SolverConfig()
                .withSolutionClass(Schedule.class)
                .withEntityClasses(Shift.class)
                .withConstraintProviderClass(HarmonogramConstraintProvider.class)
                .withEnvironmentMode(EnvironmentMode.NO_ASSERT)
                .withTerminationConfig(new TerminationConfig()
                        .withMinutesSpentLimit(5L)
                        .withBestScoreFeasible(true));

        SolverFactory<Schedule> solverFactory = SolverFactory.create(solverConfig);
        Solver<Schedule> solver = solverFactory.buildSolver();
        System.out.println("Rozpoczynam układanie grafiku...");
        Schedule solution = solver.solve(problem);

        System.out.println("\n=== UŁOŻONY GRAFIK ===");
        System.out.println("Wynik (Score): " + solution.getScore());
        for (Shift shift : solution.getShifts()) {
            String employee = shift.getEmployee() == null
                    ? "[BRAK OBSADY]"
                    : shift.getEmployee().getFullName();
            System.out.printf("Data: %s | Zmiana: %-5s | Pracownik: %s%n",
                    shift.getDate(), shift.getShiftType(), employee);
        }
        return solution;
    }
}
