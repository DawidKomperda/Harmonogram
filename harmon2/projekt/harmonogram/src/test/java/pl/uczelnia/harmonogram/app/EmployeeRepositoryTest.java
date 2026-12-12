package pl.uczelnia.harmonogram.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.time.DayOfWeek;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import pl.uczelnia.harmonogram.domain.Employee;

class EmployeeRepositoryTest {

    @TempDir
    Path tempDir;

    @Test
    void loadCreatesEmptyListWhenFileDoesNotExist() throws IOException {
        Path file = tempDir.resolve("employees.json");
        EmployeeRepository repository = new EmployeeRepository(file);

        List<Employee> employees = repository.load();

        assertTrue(employees.isEmpty());
        assertTrue(Files.exists(file));
    }

    @Test
    void loadReturnsEmptyListForBlankFile() throws IOException {
        Path file = tempDir.resolve("employees.json");
        Files.writeString(file, "   \n\t");
        EmployeeRepository repository = new EmployeeRepository(file);

        List<Employee> employees = repository.load();

        assertTrue(employees.isEmpty());
    }

    @Test
    void saveAndLoadRoundTrip() throws IOException {
        Path file = tempDir.resolve("employees.json");
        EmployeeRepository repository = new EmployeeRepository(file);
        Employee employee = new Employee("1", "Jan Kowalski",
                Employee.ContractType.FULL_TIME,
                Employee.ShiftPreference.BOTH,
                Employee.WeeklyMode.BOTH,
                java.util.Set.of(),
                java.util.Set.of(),
                true, false, false, false);

        repository.save(List.of(employee));

        assertEquals(List.of(employee), repository.load());
    }

    @Test
    void saveAndLoadWeeklyPresets() throws IOException {
        Path file = tempDir.resolve("employees.json");
        EmployeeRepository repository = new EmployeeRepository(file);
        Employee employee = new Employee("2", "Anna Kowalska",
                Employee.ContractType.CONTRACTOR,
                Employee.ShiftPreference.BOTH,
                Employee.WeeklyMode.BOTH,
                Set.of(new Employee.WeeklyPreset(DayOfWeek.MONDAY, Employee.PresetShift.NIGHT)),
                Set.of(new Employee.WeeklyPreset(DayOfWeek.FRIDAY, Employee.PresetShift.DAY)),
                false, false, false, false);

        repository.save(List.of(employee));

        assertEquals(employee, repository.load().getFirst());
    }
}
