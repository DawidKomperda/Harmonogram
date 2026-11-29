package pl.uczelnia.harmonogram.app;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import javafx.beans.property.SimpleStringProperty;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Shift;

/**
 * Table-facing view of one employee's assigned shifts and manually selected day states.
 */
final class ScheduleRow {

    final Employee employee;
    // The displayed value includes both solver assignments and manual/preset state overrides.
    final Map<LocalDate, String> statesByDate = new HashMap<>();

    ScheduleRow(Employee employee) {
        this.employee = employee;
    }

    void addShift(Shift shift) {
        String shiftCode = shift.getShiftType() == Shift.ShiftType.DAY ? "D" : "N";
        statesByDate.put(shift.getDate(), shiftCode);
    }

    SimpleStringProperty employeeNameProperty() {
        return new SimpleStringProperty(employee.getFullName());
    }

    SimpleStringProperty shiftForDayProperty(int day) {
        String value = statesByDate.entrySet().stream()
                .filter(entry -> entry.getKey().getDayOfMonth() == day)
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse("");
        return new SimpleStringProperty(value);
    }

    String stateFor(LocalDate date) {
        return statesByDate.getOrDefault(date, "");
    }

    SimpleStringProperty shiftCountProperty() {
        long count = statesByDate.values().stream()
                .filter(state -> state.equals("D") || state.equals("N"))
                .count();
        return new SimpleStringProperty(String.valueOf(count));
    }
}
