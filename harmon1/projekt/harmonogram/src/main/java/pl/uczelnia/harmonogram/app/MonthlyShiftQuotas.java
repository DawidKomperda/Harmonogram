package pl.uczelnia.harmonogram.app;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import pl.uczelnia.harmonogram.domain.Employee;

/**
 * Monthly shift targets shared by employment type, with optional per-contractor targets.
 */
public final class MonthlyShiftQuotas {

    private Map<Employee.ContractType, Integer> employeeTypeTargets =
            new EnumMap<>(Employee.ContractType.class);
    private Map<String, Integer> contractorTargets = new HashMap<>();

    public MonthlyShiftQuotas() {
        employeeTypeTargets.put(Employee.ContractType.FULL_TIME, 14);
        employeeTypeTargets.put(Employee.ContractType.THREE_QUARTERS, 10);
        employeeTypeTargets.put(Employee.ContractType.PART_TIME, 6);
        employeeTypeTargets.put(Employee.ContractType.ONE_QUARTER, 3);
    }

    void ensureContractorDefaults(List<Employee> employees) {
        employees.stream()
                .filter(employee -> employee.getContractType() == Employee.ContractType.CONTRACTOR)
                .forEach(employee -> contractorTargets.putIfAbsent(employee.getId(), 14));
    }

    public Map<Employee.ContractType, Integer> getEmployeeTypeTargets() {
        return employeeTypeTargets;
    }

    public Map<String, Integer> getContractorTargets() {
        return contractorTargets;
    }

    Integer targetFor(Employee employee) {
        return employee.getContractType() == Employee.ContractType.CONTRACTOR
                ? contractorTargets.getOrDefault(employee.getId(), 14)
                : employeeTypeTargets.get(employee.getContractType());
    }
}
