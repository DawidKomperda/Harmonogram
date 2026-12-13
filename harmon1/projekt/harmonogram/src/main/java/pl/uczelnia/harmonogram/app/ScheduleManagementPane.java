package pl.uczelnia.harmonogram.app;

import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javafx.concurrent.Task;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableView;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pl.uczelnia.harmonogram.domain.DailyShiftDemand;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;

/**
 * Schedule screen: month selection, solver actions, and manual day states.
 */
final class ScheduleManagementPane extends BorderPane {

    private final List<Employee> employees;
    private final ScheduleService scheduleService;
    private final ScheduleRepository scheduleRepository;
    private final ShiftDemandRepository shiftDemandRepository;
    private final MonthlyShiftQuotaRepository shiftQuotaRepository;
    private final ScheduleTableBuilder tableBuilder;
    private final ScheduleSettingsBuilder settingsBuilder = new ScheduleSettingsBuilder();
    private final TableView<ScheduleRow> shiftTable = new TableView<>();
    private final GridPane demandTable = new GridPane();
    private final VBox quotaContainer = new VBox();
    private final ComboBox<Integer> yearBox = new ComboBox<>();
    private final ComboBox<Integer> monthBox = new ComboBox<>();
    private final Label scoreLabel = new Label("Brak wygenerowanego grafiku");
    private final Button generateButton = new Button("Generuj grafik");
    private final Button deleteScheduleButton = new Button("Usuń grafik miesiąca");
    private Schedule schedule;
    private Map<LocalDate, DailyShiftDemand> shiftDemands;
    private MonthlyShiftQuotas monthlyShiftQuotas = new MonthlyShiftQuotas();
    private boolean shiftDemandsLoaded;
    private boolean monthlyShiftQuotasLoaded;
    private ScheduleRow selectedScheduleRow;
    private LocalDate selectedScheduleDate;

    ScheduleManagementPane(List<Employee> employees, Schedule initialSchedule,
                          ScheduleService scheduleService, ScheduleRepository scheduleRepository,
                          ShiftDemandRepository shiftDemandRepository,
                          MonthlyShiftQuotaRepository shiftQuotaRepository) {
        this.employees = employees;
        this.schedule = initialSchedule;
        this.scheduleService = scheduleService;
        this.scheduleRepository = scheduleRepository;
        this.shiftDemandRepository = shiftDemandRepository;
        this.shiftQuotaRepository = shiftQuotaRepository;
        this.tableBuilder = new ScheduleTableBuilder(scheduleRepository);
        buildScreen();
    }

    /**
     * Assembles the month controls and schedule table.
     */
    private void buildScreen() {
        YearMonth currentMonth = YearMonth.now();
        yearBox.setItems(FXCollections.observableArrayList(
                currentMonth.getYear(), currentMonth.getYear() + 1));
        yearBox.setValue(currentMonth.getYear());
        monthBox.setItems(FXCollections.observableArrayList(1, 2, 3, 4, 5, 6,
                7, 8, 9, 10, 11, 12));
        monthBox.setValue(currentMonth.getMonthValue());
        yearBox.valueProperty().addListener((observable, oldValue, newValue) -> refreshScheduleTable());
        monthBox.valueProperty().addListener((observable, oldValue, newValue) -> refreshScheduleTable());

        deleteScheduleButton.setOnAction(event -> deleteCurrentMonthSchedule());
        generateButton.setOnAction(event -> generateSchedule());

        HBox controls = new HBox(8, new Label("Rok:"), yearBox,
                new Label("Miesiąc:"), monthBox, generateButton, deleteScheduleButton, scoreLabel);
        controls.setPadding(new Insets(12));

        VBox scheduleContent = new VBox(0, shiftTable, demandTable, quotaContainer);
        ScrollPane scheduleScrollPane = new ScrollPane(scheduleContent);
        scheduleScrollPane.setFitToHeight(false);
        scheduleScrollPane.setPannable(true);
        setCenter(scheduleScrollPane);
        setTop(controls);
        refreshScheduleTable();
    }

    /**
     * Builds a problem from the selected month, rejects impossible staffing totals, and only
     * displays a solver result when every hard constraint is satisfied.
     */
    private void generateSchedule() {
        YearMonth month = selectedMonth();
        if (!shiftDemandsLoaded) {
            AppDialogs.showInputError(
                    "Nie można wygenerować grafiku, ponieważ nie udało się wczytać obsady zmian.");
            return;
        }
        if (!monthlyShiftQuotasLoaded) {
            AppDialogs.showInputError(
                    "Nie można wygenerować grafiku, ponieważ nie udało się wczytać limitów zmian.");
            return;
        }
        Schedule problem = scheduleService.createProblem(
                month, employees, shiftDemands, monthlyShiftQuotas);
        int fixedShifts = employees.stream()
                .filter(employee -> employee.getContractType() != Employee.ContractType.CONTRACTOR)
                .mapToInt(employee ->
                        monthlyShiftQuotas.getEmployeeTypeTargets().get(employee.getContractType()))
                .sum();
        int employeeTargets = monthlyEmployeeShiftTotal();
        int demandCount = totalDemandedShifts();
        if (employeeTargets < demandCount) {
            AppDialogs.showScheduleWarning("Suma celów zmian pracowników (" + employeeTargets
                    + ") jest mniejsza niż zapotrzebowanie (" + demandCount + "). "
                    + "Grafik będzie kontynuowany, ale kontraktorzy mogą dostać więcej zmian "
                    + "niż ich cel.");
        }
        int weekendDays = weekendDaysWithDemand(month);
        int weekendContractorShifts = (int) employees.stream()
                .filter(employee -> employee.getContractType() == Employee.ContractType.CONTRACTOR)
                .filter(employee -> employee.getWeeklyMode() == Employee.WeeklyMode.WEEKENDS_ONLY)
                .filter(employee -> !employee.isWorkOnlyAsLastResort())
                .count() * weekendDays;
        boolean hasAvailableContractor = employees.stream()
                .filter(employee -> employee.getContractType() == Employee.ContractType.CONTRACTOR)
                .anyMatch(employee ->
                        employee.getWeeklyMode() != Employee.WeeklyMode.WEEKENDS_ONLY);
        int remainingShifts = demandCount - fixedShifts - weekendContractorShifts;
        if (remainingShifts < 0) {
            AppDialogs.showInputError("Zapotrzebowanie obejmuje " + demandCount
                    + " zmian, ale umowy wymagają co najmniej "
                    + (fixedShifts + weekendContractorShifts) + ".");
            return;
        }
        if (remainingShifts > 0 && !hasAvailableContractor) {
            AppDialogs.showInputError("Zapotrzebowanie na " + demandCount + " zmian wymaga "
                    + remainingShifts + " dodatkowych zmian kontraktorów, ale nie ma dostępnego "
                    + "kontraktora do ich przydzielenia.");
            return;
        }

        Map<String, String> manualStates;
        try {
            manualStates = scheduleRepository.loadManualStates(month.toString());
            scheduleRepository.saveManualStates(month.toString(), manualStates);
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się wczytać zapisanych ręcznych zmian.", exception);
            return;
        }

        try {
            scheduleService.applySavedStates(problem, month, manualStates);
        } catch (IllegalArgumentException exception) {
            AppDialogs.showInputError(exception.getMessage());
            return;
        }

        runSolverInBackground(month, problem, manualStates);
    }

    private void runSolverInBackground(YearMonth month, Schedule problem,
                                       Map<String, String> manualStates) {
        generateButton.setDisable(true);
        deleteScheduleButton.setDisable(true);
        yearBox.setDisable(true);
        monthBox.setDisable(true);
        shiftTable.setDisable(true);
        demandTable.setDisable(true);
        quotaContainer.setDisable(true);
        scoreLabel.setText("Układanie grafiku w tle...");

        Task<Schedule> task = new Task<>() {
            @Override
            protected Schedule call() {
                return scheduleService.solve(problem);
            }
        };
        task.setOnSucceeded(event -> {
            try {
                Schedule result = task.getValue();
                if (result.getScore() == null || result.getScore().hardScore() != 0) {
                    String score = result.getScore() == null
                            ? "brak wyniku" : result.getScore().toString();
                    AppDialogs.showInputError("Nie udało się wygenerować poprawnego grafiku. "
                            + "Wynik hard musi wynosić 0, a wynosi: " + score);
                    scoreLabel.setText("Grafik odrzucony: " + score);
                    return;
                }

                schedule = result;
                configureScheduleTable(month, result, false);
                applyManualDayOffStates(month, manualStates);
                scoreLabel.setText("Wynik: " + result.getScore() + " | " + monthlyQuotaSummary());
                saveScheduleStates(month);
            } finally {
                setGenerationControlsEnabled(true);
            }
        });
        task.setOnFailed(event -> {
            try {
                Throwable failure = task.getException();
                String message = failure == null ? "Nieznany błąd." : failure.getMessage();
                AppDialogs.showInputError("Nie udało się wygenerować grafiku: " + message);
                scoreLabel.setText("Błąd generowania grafiku: " + message);
            } finally {
                setGenerationControlsEnabled(true);
            }
        });

        Thread solverThread = new Thread(task, "harmonogram-solver");
        solverThread.setDaemon(true);
        solverThread.start();
    }

    private void setGenerationControlsEnabled(boolean enabled) {
        generateButton.setDisable(!enabled);
        deleteScheduleButton.setDisable(!enabled);
        yearBox.setDisable(!enabled);
        monthBox.setDisable(!enabled);
        shiftTable.setDisable(!enabled);
        demandTable.setDisable(!enabled);
        quotaContainer.setDisable(!enabled);
    }

    private void deleteCurrentMonthSchedule() {
        if (yearBox.getValue() == null || monthBox.getValue() == null) {
            return;
        }
        YearMonth month = selectedMonth();
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        confirmation.setTitle("Usuń grafik");
        confirmation.setHeaderText("Usunąć zapisany grafik dla " + month + "?");
        confirmation.setContentText("Ta operacja usunie wszystkie ręczne przypisania z tego miesiąca.");
        if (confirmation.showAndWait().orElse(null) != ButtonType.OK) {
            return;
        }
        try {
            scheduleRepository.delete(month.toString());
            refreshScheduleTable();
            scoreLabel.setText("Usunięto grafik: " + month);
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się usunąć grafiku.", exception);
        }
    }

    /**
     * Recreates unassigned shift entities for the selected month while retaining the employee pool.
     */
    private void refreshScheduleTable() {
        if (yearBox.getValue() == null || monthBox.getValue() == null) {
            return;
        }
        YearMonth month = selectedMonth();
        try {
            shiftDemands = shiftDemandRepository.load(month);
            shiftDemandsLoaded = true;
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się wczytać liczby zmian.", exception);
            shiftDemands = ShiftDemandRepository.defaultsForMonth(month);
            shiftDemandsLoaded = false;
        }
        try {
            monthlyShiftQuotas = shiftQuotaRepository.load(month);
            monthlyShiftQuotas.ensureContractorDefaults(employees);
            monthlyShiftQuotasLoaded = true;
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się wczytać limitów zmian.", exception);
            monthlyShiftQuotas = new MonthlyShiftQuotas();
            monthlyShiftQuotas.ensureContractorDefaults(employees);
            monthlyShiftQuotasLoaded = false;
        }
        schedule = scheduleService.createProblem(month, employees, shiftDemands, monthlyShiftQuotas);
        configureScheduleTable(month, schedule, true);
        scoreLabel.setText(shiftDemandsLoaded
                ? "Grafik: " + month + " | " + monthlyQuotaSummary()
                : "Nie wczytano zapotrzebowania: " + month);
    }

    private void configureScheduleTable(YearMonth month, Schedule result, boolean loadSavedStates) {
        VBox quotaFields = settingsBuilder.configureQuotaTable(monthlyShiftQuotas,
                (contractType, target) -> saveEmployeeTypeQuota(month, contractType, target));
        quotaContainer.getChildren().setAll(
                new Label("Suma zmian wszystkich pracowników: " + monthlyEmployeeShiftTotal()),
                quotaFields);
        quotaContainer.setSpacing(4);
        quotaContainer.setPadding(new Insets(0, 8, 6, 8));
        settingsBuilder.configureDemandTable(demandTable, month, shiftDemands,
                (date, demand) -> saveShiftDemand(month, date, demand));
        tableBuilder.configure(shiftTable, month, result, monthlyShiftQuotas, loadSavedStates,
                (row, date) -> row == selectedScheduleRow && date.equals(selectedScheduleDate),
                (row, date) -> {
                    selectedScheduleRow = row;
                    selectedScheduleDate = date;
                    shiftTable.getSelectionModel().clearSelection();
                    shiftTable.refresh();
                    editScheduleCell(row, date);
                },
                (employee, target) -> saveContractorQuota(month, employee, target));
    }

    private void saveEmployeeTypeQuota(YearMonth month, Employee.ContractType contractType,
                                       int target) {
        Integer previousTarget = monthlyShiftQuotas.getEmployeeTypeTargets()
                .put(contractType, target);
        try {
            shiftQuotaRepository.save(month, monthlyShiftQuotas);
            monthlyShiftQuotasLoaded = true;
            scoreLabel.setText("Limity zapisane — wygeneruj grafik ponownie. "
                    + monthlyQuotaSummary());
        } catch (IOException exception) {
            monthlyShiftQuotas.getEmployeeTypeTargets().put(contractType, previousTarget);
            AppDialogs.showStorageError("Nie udało się zapisać limitów zmian.", exception);
        }
        configureScheduleTable(month, schedule, true);
    }

    private void saveContractorQuota(YearMonth month, Employee employee, Integer target) {
        Integer previousTarget = monthlyShiftQuotas.getContractorTargets().get(employee.getId());
        if (target == null) {
            monthlyShiftQuotas.getContractorTargets().remove(employee.getId());
        } else {
            monthlyShiftQuotas.getContractorTargets().put(employee.getId(), target);
        }
        try {
            shiftQuotaRepository.save(month, monthlyShiftQuotas);
            monthlyShiftQuotasLoaded = true;
            scoreLabel.setText("Limity zapisane — wygeneruj grafik ponownie. "
                    + monthlyQuotaSummary());
        } catch (IOException exception) {
            if (previousTarget == null) {
                monthlyShiftQuotas.getContractorTargets().remove(employee.getId());
            } else {
                monthlyShiftQuotas.getContractorTargets().put(employee.getId(), previousTarget);
            }
            AppDialogs.showStorageError("Nie udało się zapisać limitów zmian.", exception);
        }
        configureScheduleTable(month, schedule, true);
    }

    private void saveShiftDemand(YearMonth month, LocalDate date, DailyShiftDemand demand) {
        DailyShiftDemand previousDemand = shiftDemands.put(date, demand);
        try {
            shiftDemandRepository.save(month, shiftDemands);
            shiftDemandsLoaded = true;
            scoreLabel.setText("Obsada zmieniona — wygeneruj grafik ponownie.");
        } catch (IOException exception) {
            shiftDemands.put(date, previousDemand);
            settingsBuilder.configureDemandTable(demandTable, month, shiftDemands,
                    (changedDate, changedDemand) ->
                            saveShiftDemand(month, changedDate, changedDemand));
            AppDialogs.showStorageError("Nie udało się zapisać liczby zmian.", exception);
        }
    }

    /**
     * Persists non-empty cell overrides using an employee/date key; empty states are intentionally
     * omitted so clearing a cell removes its saved assignment.
     */
    private void saveScheduleStates(YearMonth month) {
        Map<String, String> states = new HashMap<>();
        for (ScheduleRow row : shiftTable.getItems()) {
            for (Map.Entry<LocalDate, String> entry : row.statesByDate.entrySet()) {
                if (!entry.getValue().isEmpty()) {
                    states.put(ScheduleTableBuilder.stateKey(row.employee, entry.getKey()),
                            entry.getValue());
                }
            }
        }
        try {
            scheduleRepository.save(month.toString(), states);
        } catch (IOException exception) {
            AppDialogs.showStorageError("Nie udało się zapisać grafiku.", exception);
        }
    }

    private void applyManualDayOffStates(YearMonth month, Map<String, String> manualStates) {
        for (ScheduleRow row : shiftTable.getItems()) {
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                String state = manualStates.get(ScheduleTableBuilder.stateKey(row.employee, date));
                if ("OFF".equals(state)) {
                    row.statesByDate.put(date, state);
                }
            }
        }
    }

    /**
     * Offers shift/day-off overrides while preventing work assignments on recurring preset days
     * off.
     */
    private void editScheduleCell(ScheduleRow row, LocalDate date) {
        ContextMenu menu = new ContextMenu();
        if (!isPresetDayOff(row.employee, date)) {
            menu.getItems().add(menuItem("Dzień", "D", row, date));
            menu.getItems().add(menuItem("Noc", "N", row, date));
        }
        menu.getItems().add(menuItem("Dzień wolny", "OFF", row, date));
        menu.getItems().add(menuItem("Wyczyść",
                isPresetDayOff(row.employee, date) ? "OFF" : "", row, date));
        menu.show(shiftTable, javafx.geometry.Side.BOTTOM, 0, 0);
    }

    private boolean isPresetDayOff(Employee employee, LocalDate date) {
        return employee.getPresetDaysOff() != null
                && employee.getPresetDaysOff().stream()
                        .anyMatch(preset -> preset != null
                                && preset.getDayOfWeek() == date.getDayOfWeek());
    }

    /**
     * Creates one cell action and immediately refreshes both the visible table and persisted state.
     */
    private MenuItem menuItem(String title, String state, ScheduleRow row, LocalDate date) {
        MenuItem item = new MenuItem(title);
        item.setOnAction(event -> {
            row.statesByDate.put(date, state);
            selectedScheduleRow = row;
            selectedScheduleDate = date;
            shiftTable.refresh();
            YearMonth month = YearMonth.from(date);
            saveScheduleStates(month);
            try {
                scheduleRepository.saveManualState(month.toString(),
                        ScheduleTableBuilder.stateKey(row.employee, date), state);
            } catch (IOException exception) {
                AppDialogs.showStorageError("Nie udało się zapisać ręcznej zmiany.", exception);
            }
        });
        return item;
    }

    private YearMonth selectedMonth() {
        return YearMonth.of(yearBox.getValue(), monthBox.getValue());
    }

    /** Counts weekend dates with at least one requested shift for capacity estimates. */
    private int weekendDaysWithDemand(YearMonth month) {
        int weekendDays = 0;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            DailyShiftDemand demand = shiftDemands.get(date);
            boolean hasDemand = demand.dayCount() > 0 || demand.nightCount() > 0;
            if (hasDemand && (date.getDayOfWeek() == java.time.DayOfWeek.SATURDAY
                    || date.getDayOfWeek() == java.time.DayOfWeek.SUNDAY)) {
                weekendDays++;
            }
        }
        return weekendDays;
    }

    private int totalDemandedShifts() {
        return shiftDemands.values().stream()
                .mapToInt(demand -> demand.dayCount() + demand.nightCount())
                .sum();
    }

    private String monthlyQuotaSummary() {
        return "Zapotrzebowanie: " + totalDemandedShifts()
                + " | suma celów: " + monthlyEmployeeShiftTotal();
    }

    private int monthlyEmployeeShiftTotal() {
        return employees.stream()
                .mapToInt(monthlyShiftQuotas::targetFor)
                .sum();
    }
}
