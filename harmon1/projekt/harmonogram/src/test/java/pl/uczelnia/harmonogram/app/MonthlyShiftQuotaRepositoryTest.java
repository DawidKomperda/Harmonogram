package pl.uczelnia.harmonogram.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.time.YearMonth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.uczelnia.harmonogram.domain.Employee;

class MonthlyShiftQuotaRepositoryTest {

    @TempDir
    java.nio.file.Path tempDir;

    @Test
    void savesTargetsPerMonthAndRetainsDefaultsForOtherMonths() throws IOException {
        MonthlyShiftQuotaRepository repository =
                new MonthlyShiftQuotaRepository(tempDir.resolve("quotas.json"));
        YearMonth december = YearMonth.of(2026, 12);
        MonthlyShiftQuotas quotas = repository.load(december);
        quotas.getEmployeeTypeTargets().put(Employee.ContractType.FULL_TIME, 12);
        quotas.getContractorTargets().put("17", 5);

        repository.save(december, quotas);

        MonthlyShiftQuotas reloaded = repository.load(december);
        assertEquals(12, reloaded.getEmployeeTypeTargets()
                .get(Employee.ContractType.FULL_TIME));
        assertEquals(5, reloaded.getContractorTargets().get("17"));
        assertEquals(14, repository.load(december.plusMonths(1))
                .getEmployeeTypeTargets().get(Employee.ContractType.FULL_TIME));
    }
}
