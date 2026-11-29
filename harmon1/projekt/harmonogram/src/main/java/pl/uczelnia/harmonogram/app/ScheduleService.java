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
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;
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
        return createProblem(month, Map.of(), Map.of(), employees);
    }

    /**
     * Creates day and night shift entities using per-date staffing requirements.
     * Missing dates retain the application's defaults of three day and two night shifts.
     */
    Schedule createProblem(YearMonth month, Map<LocalDate, Integer> dayShiftCounts,
                           Map<LocalDate, Integer> nightShiftCounts, List<Employee> employees) {
        List<Shift> shifts = new ArrayList<>();
        int shiftId = 1;

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            int dayShifts = dayShiftCounts.getOrDefault(date, 3);
            int nightShifts = nightShiftCounts.getOrDefault(date, 2);

            for (int index = 0; index < dayShifts; index++) {
                shifts.add(new Shift("S" + shiftId++, date, Shift.ShiftType.DAY, null));
            }
            for (int index = 0; index < nightShifts; index++) {
                shifts.add(new Shift("S" + shiftId++, date, Shift.ShiftType.NIGHT, null));
            }
        }

        System.out.println("Wygenerowano " + shifts.size() + " zmian do obsadzenia w miesiącu.");
        // A separate list prevents solver-side solution changes from mutating the employee editor's
        // shared source list.
        return new Schedule(new ArrayList<>(employees), shifts, null);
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
                .withEnvironmentMode(EnvironmentMode.FULL_ASSERT)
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
