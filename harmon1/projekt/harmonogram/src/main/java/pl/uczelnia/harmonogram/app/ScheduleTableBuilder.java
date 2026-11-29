package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

import javafx.collections.FXCollections;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.VBox;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;

/**
 * Converts a solved schedule into employee rows and configures the month-by-day table.
 */
final class ScheduleTableBuilder {

    private final ScheduleRepository scheduleRepository;

    ScheduleTableBuilder(ScheduleRepository scheduleRepository) {
        this.scheduleRepository = scheduleRepository;
    }

    /**
     * Rebuilds the table columns and rows, then applies saved states and recurring days off.
     */
    void configure(TableView<ScheduleRow> table, YearMonth month, Schedule schedule,
                   boolean loadSavedStates, BiPredicate<ScheduleRow, LocalDate> isSelected,
                   BiConsumer<ScheduleRow, LocalDate> onCellClicked) {
        table.getColumns().clear();

        TableColumn<ScheduleRow, String> employeeColumn = new TableColumn<>("Pracownik");
        employeeColumn.setCellValueFactory(cell -> cell.getValue().employeeNameProperty());
        employeeColumn.setPrefWidth(180);
        table.getColumns().add(employeeColumn);

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            int dayNumber = day;
            LocalDate date = month.atDay(day);
            Label weekdayLabel = new Label(weekdayLetter(date.getDayOfWeek()));
            Label dayLabel = new Label(String.valueOf(day));
            VBox header = new VBox(weekdayLabel, dayLabel);
            header.setAlignment(Pos.CENTER);
            TableColumn<ScheduleRow, String> dayColumn = new TableColumn<>();
            dayColumn.setGraphic(header);
            dayColumn.setCellValueFactory(
                    cell -> cell.getValue().shiftForDayProperty(dayNumber));
            dayColumn.setCellFactory(column -> new TableCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                        setText(null);
                        setStyle("");
                        return;
                    }

                    ScheduleRow row = getTableRow().getItem();
                    String state = row.stateFor(date);
                    setText("OFF".equals(state) ? "" : state);
                    setStyle("OFF".equals(state) ? "-fx-background-color: black;" : "");
                    setOnMouseClicked(event -> onCellClicked.accept(row, date));

                    if (isSelected.test(row, date)) {
                        setStyle(("-fx-background-color: "
                                + ("OFF".equals(state) ? "black" : "transparent")
                                + "; -fx-border-color: #2196f3; -fx-border-width: 2px;"));
                    }
                }
            });
            dayColumn.setPrefWidth(42);
            table.getColumns().add(dayColumn);
        }

        TableColumn<ScheduleRow, String> shiftCountColumn = new TableColumn<>("Liczba zmian");
        shiftCountColumn.setCellValueFactory(cell -> cell.getValue().shiftCountProperty());
        shiftCountColumn.setPrefWidth(100);
        table.getColumns().add(shiftCountColumn);

        List<Employee> employeesById = schedule.getEmployees().stream()
                .sorted(Comparator.comparingInt(ScheduleTableBuilder::numericEmployeeId)
                        .thenComparing(Employee::getId, Comparator.nullsLast(String::compareTo)))
                .toList();
        Map<Employee, ScheduleRow> rowsByEmployee = createRows(schedule, employeesById);
        if (loadSavedStates) {
            loadSavedStates(month, rowsByEmployee);
        }
        applyPresetDaysOff(month, rowsByEmployee);
        List<ScheduleRow> orderedRows = employeesById.stream().map(rowsByEmployee::get).toList();
        table.setItems(FXCollections.observableArrayList(orderedRows));
    }

    private Map<Employee, ScheduleRow> createRows(Schedule schedule, List<Employee> employees) {
        Map<Employee, ScheduleRow> rowsByEmployee = new HashMap<>();
        for (Employee employee : employees) {
            rowsByEmployee.put(employee, new ScheduleRow(employee));
        }
        for (Shift shift : schedule.getShifts()) {
            if (shift.getEmployee() != null && rowsByEmployee.containsKey(shift.getEmployee())) {
                rowsByEmployee.get(shift.getEmployee()).addShift(shift);
            }
        }
        return rowsByEmployee;
    }

    private void applyPresetDaysOff(YearMonth month, Map<Employee, ScheduleRow> rowsByEmployee) {
        for (Map.Entry<Employee, ScheduleRow> entry : rowsByEmployee.entrySet()) {
            Employee employee = entry.getKey();
            if (employee.getPresetDaysOff() == null || employee.getPresetDaysOff().isEmpty()) {
                continue;
            }
            ScheduleRow row = entry.getValue();
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                boolean isDayOff = employee.getPresetDaysOff().stream()
                        .anyMatch(preset -> preset != null
                                && preset.getDayOfWeek() == date.getDayOfWeek());
                if (isDayOff) {
                    row.statesByDate.put(date, "OFF");
                }
            }
        }
    }

    private void loadSavedStates(YearMonth month, Map<Employee, ScheduleRow> rowsByEmployee) {
        try {
            Map<String, String> states = scheduleRepository.load(month.toString());
            for (Map.Entry<Employee, ScheduleRow> entry : rowsByEmployee.entrySet()) {
                for (int day = 1; day <= month.lengthOfMonth(); day++) {
                    LocalDate date = month.atDay(day);
                    String state = states.get(stateKey(entry.getKey(), date));
                    if (state != null) {
                        entry.getValue().statesByDate.put(date, state);
                    }
                }
            }
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się wczytać grafiku.", exception);
        }
    }

    static String stateKey(Employee employee, LocalDate date) {
        return employee.getId() + "|" + date;
    }

    private static String weekdayLetter(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "P";
            case TUESDAY -> "W";
            case WEDNESDAY -> "Ś";
            case THURSDAY -> "C";
            case FRIDAY -> "P";
            case SATURDAY -> "S";
            case SUNDAY -> "N";
        };
    }

    private static int numericEmployeeId(Employee employee) {
        try {
            return Integer.parseInt(employee.getId());
        } catch (NumberFormatException | NullPointerException exception) {
            return Integer.MAX_VALUE;
        }
    }
}
