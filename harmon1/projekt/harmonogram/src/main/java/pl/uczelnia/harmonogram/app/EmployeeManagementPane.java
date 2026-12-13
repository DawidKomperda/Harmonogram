package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;
import pl.uczelnia.harmonogram.domain.Employee;

/**
 * Employee administration screen, including form validation, preset editing, and persistence.
 *
 * <p>The mutable employee list is shared with the schedule screen. Changes made here therefore
 * become the employee pool used by the next schedule refresh or generation.</p>
 */
final class EmployeeManagementPane extends BorderPane {

    private final List<Employee> employees;
    private final EmployeeRepository employeeRepository;
    private final TableView<Employee> employeeTable = new TableView<>();
    private final ObservableList<Employee> employeeItems = FXCollections.observableArrayList();

    EmployeeManagementPane(List<Employee> employees, EmployeeRepository employeeRepository) {
        this.employees = employees;
        this.employeeRepository = employeeRepository;

        loadEmployees();
        configureEmployeeTable();
        employeeItems.setAll(employees);
        employeeTable.setItems(employeeItems);

        setCenter(employeeTable);
        setTop(createEmployeeForm());
    }

    /**
     * Creates controls and actions for adding, editing, removing, and selecting employees.
     */
    private GridPane createEmployeeForm() {
        TextField idField = new TextField();
        idField.setEditable(false);
        idField.setText(nextEmployeeId());
        TextField nameField = new TextField();
        ComboBox<Employee.ContractType> contractBox =
                new ComboBox<>(FXCollections.observableArrayList(Employee.ContractType.values()));
        contractBox.setValue(Employee.ContractType.FULL_TIME);
        ComboBox<Employee.ShiftPreference> preferenceBox =
                new ComboBox<>(FXCollections.observableArrayList(Employee.ShiftPreference.values()));
        preferenceBox.setValue(Employee.ShiftPreference.BOTH);
        ComboBox<Employee.WeeklyMode> weeklyBox =
                new ComboBox<>(FXCollections.observableArrayList(Employee.WeeklyMode.values()));
        weeklyBox.setValue(Employee.WeeklyMode.BOTH);
        CheckBox bistroBox = new CheckBox("Obsługuje bistro");
        CheckBox newEmployeeBox = new CheckBox("Nowy pracownik");
        CheckBox twoOthersBox = new CheckBox("Wymaga 2 innych osób");
        CheckBox lastResortBox = new CheckBox("Tylko jako ostateczność");
        ComboBox<DayOfWeek> dayOffDayBox = dayBox();
        ComboBox<Employee.PresetShift> dayOffShiftBox = shiftBox();
        ComboBox<DayOfWeek> workingDayBox = dayBox();
        ComboBox<Employee.PresetShift> workingShiftBox = shiftBox();
        ListView<Employee.WeeklyPreset> daysOffList = presetList();
        ListView<Employee.WeeklyPreset> workingDaysList = presetList();
        Button addDayOffButton = new Button("Dodaj wolny");
        Button removeDayOffButton = new Button("Usuń wolny");
        Button addWorkingDayButton = new Button("Dodaj pracy");
        Button removeWorkingDayButton = new Button("Usuń pracy");
        Button addButton = new Button("Dodaj pracownika");
        Button editButton = new Button("Edytuj zaznaczonego");
        Button deleteButton = new Button("Usuń zaznaczonego");

        addDayOffButton.setOnAction(event -> {
            addPreset(daysOffList, dayOffDayBox, dayOffShiftBox);
            savePresetChanges(daysOffList, workingDaysList);
        });
        removeDayOffButton.setOnAction(event -> {
            removePreset(daysOffList);
            savePresetChanges(daysOffList, workingDaysList);
        });
        addWorkingDayButton.setOnAction(event -> {
            addPreset(workingDaysList, workingDayBox, workingShiftBox);
            savePresetChanges(daysOffList, workingDaysList);
        });
        removeWorkingDayButton.setOnAction(event -> {
            removePreset(workingDaysList);
            savePresetChanges(daysOffList, workingDaysList);
        });

        addButton.setOnAction(event -> {
            if (idField.getText().isBlank() || nameField.getText().isBlank()) {
                return;
            }
            Employee employee = new Employee(idField.getText().trim(), nameField.getText().trim(),
                    contractBox.getValue(), preferenceBox.getValue(), weeklyBox.getValue(),
                    new HashSet<>(daysOffList.getItems()),
                    new HashSet<>(workingDaysList.getItems()), bistroBox.isSelected(),
                    newEmployeeBox.isSelected(), twoOthersBox.isSelected(), lastResortBox.isSelected());
            employees.add(employee);
            employeeItems.add(employee);
            saveEmployees();
            daysOffList.getItems().clear();
            workingDaysList.getItems().clear();
            clearEmployeeForm(idField, nameField, bistroBox, newEmployeeBox,
                    twoOthersBox, lastResortBox);
        });

        editButton.setOnAction(event -> {
            Employee selected = employeeTabchce le.getSelectionModel().getSelectedItem();
            if (selected == null || idField.getText().isBlank() || nameField.getText().isBlank()) {
                return;
            }
            selected.setId(idField.getText().trim());
            selected.setFullName(nameField.getText().trim());
            selected.setContractType(contractBox.getValue());
            selected.setShiftPreference(preferenceBox.getValue());
            selected.setWeeklyMode(weeklyBox.getValue());
            selected.setPresetDaysOff(new HashSet<>(daysOffList.getItems()));
            selected.setPresetWorkingDays(new HashSet<>(workingDaysList.getItems()));
            selected.setOperateBistro(bistroBox.isSelected());
            selected.setNew(newEmployeeBox.isSelected());
            selected.setRequiresAtLeastTwoOthers(twoOthersBox.isSelected());
            selected.setWorkOnlyAsLastResort(lastResortBox.isSelected());
            saveEmployees();
            daysOffList.getItems().clear();
            workingDaysList.getItems().clear();
            employeeTable.refresh();
            clearEmployeeForm(idField, nameField, bistroBox, newEmployeeBox,
                    twoOthersBox, lastResortBox);
        });

        deleteButton.setOnAction(event -> {
            Employee selected = employeeTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                employees.remove(selected);
                employeeItems.remove(selected);
                saveEmployees();
                clearEmployeeForm(idField, nameField, bistroBox, newEmployeeBox,
                        twoOthersBox, lastResortBox);
            }
        });

        employeeTable.getSelectionModel().selectedItemProperty()
                .addListener((observable, oldValue, selected) -> {
                    if (selected != null) {
                        idField.setText(selected.getId());
                        nameField.setText(selected.getFullName());
                        contractBox.setValue(selected.getContractType());
                        preferenceBox.setValue(selected.getShiftPreference());
                        weeklyBox.setValue(selected.getWeeklyMode());
                        daysOffList.setItems(FXCollections.observableArrayList(
                                selected.getPresetDaysOff() == null
                                        ? java.util.Set.<Employee.WeeklyPreset>of()
                                        : selected.getPresetDaysOff()));
                        workingDaysList.setItems(FXCollections.observableArrayList(
                                selected.getPresetWorkingDays() == null
                                        ? java.util.Set.<Employee.WeeklyPreset>of()
                                        : selected.getPresetWorkingDays()));
                        bistroBox.setSelected(selected.isOperateBistro());
                        newEmployeeBox.setSelected(selected.isNew());
                        twoOthersBox.setSelected(selected.isRequiresAtLeastTwoOthers());
                        lastResortBox.setSelected(selected.isWorkOnlyAsLastResort());
                    }
                });

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.setPadding(new Insets(12));
        form.addRow(0, new Label("ID:"), idField,
                new Label("Imię i nazwisko:"), nameField);
        form.addRow(1, new Label("Umowa:"), contractBox,
                new Label("Preferencja:"), preferenceBox);
        form.addRow(2, new Label("Tryb tygodniowy:"), weeklyBox, bistroBox, newEmployeeBox);
        form.addRow(3, twoOthersBox, lastResortBox);
        form.addRow(4, new Label("Dni wolne:"), daysOffList);
        form.addRow(5, new Label("Wolny dzień tygodnia:"), dayOffDayBox,
                new Label("Wolna zmiana:"), dayOffShiftBox, addDayOffButton, removeDayOffButton);
        form.addRow(6, new Label("Dni pracy:"), workingDaysList);
        form.addRow(7, new Label("Dzień pracy tygodnia:"), workingDayBox,
                new Label("Zmiana pracy:"), workingShiftBox,
                addWorkingDayButton, removeWorkingDayButton);
        form.addRow(8, addButton, editButton, deleteButton);
        return form;
    }

    private ListView<Employee.WeeklyPreset> presetList() {
        ListView<Employee.WeeklyPreset> list = new ListView<>();
        list.setPrefHeight(70);
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Employee.WeeklyPreset item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null
                        : weekdayName(item.getDayOfWeek()) + " - " + presetShiftName(item.getShift()));
            }
        });
        return list;
    }

    private ComboBox<DayOfWeek> dayBox() {
        ComboBox<DayOfWeek> box =
                new ComboBox<>(FXCollections.observableArrayList(DayOfWeek.values()));
        box.setValue(DayOfWeek.MONDAY);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(DayOfWeek value) {
                return value == null ? "" : weekdayName(value);
            }

            @Override
            public DayOfWeek fromString(String value) {
                return null;
            }
        });
        return box;
    }

    private ComboBox<Employee.PresetShift> shiftBox() {
        ComboBox<Employee.PresetShift> box =
                new ComboBox<>(FXCollections.observableArrayList(Employee.PresetShift.values()));
        box.setValue(Employee.PresetShift.BOTH);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Employee.PresetShift value) {
                return value == null ? "" : presetShiftName(value);
            }

            @Override
            public Employee.PresetShift fromString(String value) {
                return null;
            }
        });
        return box;
    }

    private void addPreset(ListView<Employee.WeeklyPreset> list,
                           ComboBox<DayOfWeek> dayBox,
                           ComboBox<Employee.PresetShift> shiftBox) {
        Employee.WeeklyPreset preset =
                new Employee.WeeklyPreset(dayBox.getValue(), shiftBox.getValue());
        if (!list.getItems().contains(preset)) {
            list.getItems().add(preset);
        }
    }

    private void removePreset(ListView<Employee.WeeklyPreset> list) {
        int selectedIndex = list.getSelectionModel().getSelectedIndex();
        if (selectedIndex >= 0) {
            list.getItems().remove(selectedIndex);
        }
    }

    /**
     * Applies edited recurring presets to the selected employee and saves them immediately.
     */
    private void savePresetChanges(ListView<Employee.WeeklyPreset> daysOffList,
                                   ListView<Employee.WeeklyPreset> workingDaysList) {
        Employee selected = employeeTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            return;
        }
        selected.setPresetDaysOff(new HashSet<>(daysOffList.getItems()));
        selected.setPresetWorkingDays(new HashSet<>(workingDaysList.getItems()));
        saveEmployees();
        employeeTable.refresh();
    }

    private String weekdayName(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "Poniedziałek";
            case TUESDAY -> "Wtorek";
            case WEDNESDAY -> "Środa";
            case THURSDAY -> "Czwartek";
            case FRIDAY -> "Piątek";
            case SATURDAY -> "Sobota";
            case SUNDAY -> "Niedziela";
        };
    }

    private String presetShiftName(Employee.PresetShift shift) {
        return switch (shift) {
            case DAY -> "Dzień";
            case NIGHT -> "Noc";
            case BOTH -> "Dzień i noc";
        };
    }

    /**
     * Loads saved employees into the shared in-memory list. The initial defaults are written when
     * the persistence file is empty.
     */
    private void loadEmployees() {
        try {
            List<Employee> savedEmployees = employeeRepository.load();
            if (!savedEmployees.isEmpty()) {
                employees.clear();
                employees.addAll(savedEmployees);
            } else {
                employeeRepository.save(employees);
            }
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się wczytać pracowników.", exception);
        }
    }

    /** Writes the current shared employee list to the JSON repository. */
    private void saveEmployees() {
        try {
            employeeRepository.save(employees);
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się zapisać pracowników.", exception);
        }
    }

    private void clearEmployeeForm(TextField idField, TextField nameField,
                                   CheckBox bistroBox, CheckBox newEmployeeBox,
                                   CheckBox twoOthersBox, CheckBox lastResortBox) {
        idField.clear();
        idField.setText(nextEmployeeId());
        nameField.clear();
        bistroBox.setSelected(false);
        newEmployeeBox.setSelected(false);
        twoOthersBox.setSelected(false);
        lastResortBox.setSelected(false);
        employeeTable.getSelectionModel().clearSelection();
    }

    /**
     * Picks the first unused positive numeric ID, ignoring existing non-numeric employee IDs.
     */
    private String nextEmployeeId() {
        HashSet<Integer> numericIds = new HashSet<>();
        for (Employee employee : employees) {
            try {
                numericIds.add(Integer.parseInt(employee.getId()));
            } catch (NumberFormatException | NullPointerException ignored) {
                // Non-numeric IDs do not occupy a numeric ID in the form.
            }
        }

        int nextId = 1;
        while (numericIds.contains(nextId)) {
            nextId++;
        }
        return String.valueOf(nextId);
    }

    private void configureEmployeeTable() {
        employeeTable.getColumns().add(column("ID", "id"));
        employeeTable.getColumns().add(column("Imię i nazwisko", "fullName"));
        employeeTable.getColumns().add(column("Umowa", "contractType"));
        employeeTable.getColumns().add(column("Preferencja", "shiftPreference"));
        employeeTable.getColumns().add(column("Tryb tygodniowy", "weeklyMode"));
    }

    private TableColumn<Employee, Object> column(String title, String property) {
        TableColumn<Employee, Object> column = new TableColumn<>(title);
        column.setCellValueFactory(new PropertyValueFactory<>(property));
        return column;
    }
}
