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

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import pl.uczelnia.harmonogram.domain.DailyShiftDemand;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Schedule;
import pl.uczelnia.harmonogram.domain.Shift;

/**
 * Konwertuje rozwiązanie harmonogramu na wiersze pracowników i buduje tabele miesiąca.
 * Klasa jest odpowiedzialna wyłącznie za warstwę prezentacji JavaFX oraz scalanie
 * przydziałów solvera z zapisanymi stanami komórek i stałymi dniami wolnymi.
 */
final class ScheduleTableBuilder {

    // Repozytorium udostępnia zapisane ręcznie stany komórek dla poszczególnych miesięcy.
    private final ScheduleRepository scheduleRepository;

    // Wstrzyknięcie repozytorium pozwala tej klasie odczytać wcześniejsze zmiany użytkownika.
    ScheduleTableBuilder(ScheduleRepository scheduleRepository) {
        this.scheduleRepository = scheduleRepository;
    }

    /**
     * Odtwarza całą strukturę tabeli i wszystkie jej wiersze dla wskazanego miesiąca.
     * Najpierw tworzy nagłówki i kolumny, następnie scala dane pracowników,
     * przydziały zmian, zapisane stany oraz dni wolne i przekazuje wiersze do JavaFX.
     */
    void configure(TableView<ScheduleRow> table, YearMonth month, Schedule schedule,
                   boolean loadSavedStates, BiPredicate<ScheduleRow, LocalDate> isSelected,
                   BiConsumer<ScheduleRow, LocalDate> onCellClicked) {
        // Usunięcie starych kolumn jest konieczne, ponieważ liczba dni zależy od miesiąca
        // i poprzednia konfiguracja tabeli nie może zostać ponownie użyta.
        table.getColumns().clear();

        TableColumn<ScheduleRow, String> employeeColumn = new TableColumn<>("Pracownik");
        employeeColumn.setCellValueFactory(cell ->
                new SimpleStringProperty(cell.getValue().employee.getFullName()));
        employeeColumn.setPrefWidth(180);
        employeeColumn.setMinWidth(180);
        employeeColumn.setMaxWidth(180);
        employeeColumn.setResizable(false);
        table.getColumns().add(employeeColumn);

        // Pętla tworzy osobną kolumnę dla każdego dnia rzeczywistego miesiąca.
        // lengthOfMonth() uwzględnia np. 28, 29, 30 lub 31 dni.
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            // LocalDate reprezentuje konkretną datę: rok, miesiąc i numer dnia.
            LocalDate date = month.atDay(day);

            // Nagłówek składa się z dwupoziomowego VBox: skrótu dnia i numeru dnia.
            Label weekdayLabel = new Label(weekdayLetter(date.getDayOfWeek()));
            Label dayLabel = new Label(String.valueOf(day));
            VBox header = new VBox(weekdayLabel, dayLabel);
            header.setAlignment(Pos.CENTER);

            // Dla zwykłej kolumny dnia nie jest potrzebna tekstowa nazwa;
            // zamiast tego jako nagłówek zostaje ustawiony utworzony obiekt VBox.
            TableColumn<ScheduleRow, String> dayColumn = new TableColumn<>();
            dayColumn.setGraphic(header);

            dayColumn.setCellValueFactory(
                    cell -> new SimpleStringProperty(
                            cell.getValue().stateFor(date)));

            // CellFactory definiuje, jak dana komórka jest rysowana i jak reaguje na kliknięcie.
            dayColumn.setCellFactory(column -> new TableCell<>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);

                    // Zabezpieczenie pustych lub chwilowo niepowiązanych z wierszem komórek.
                    // Jeśli wiersz nie istnieje, komórka nie może mieć tekstu ani stylu.
                    if (empty || getTableRow() == null || getTableRow().getItem() == null) {
                        setText(null);
                        setGraphic(null);
                        setStyle("");
                        setOnMouseClicked(null);
                        return;
                    }

                    ScheduleRow row = getTableRow().getItem();
                    String state = row.stateFor(date);

                    // Stan "OFF" jest tylko oznaczeniem dnia wolnego, dlatego tabeli nie
                    // wyświetla tekstu; zamiast tego komórka otrzymuje czarne tło.
                    setText("OFF".equals(state) ? "" : state);
                    setStyle("OFF".equals(state) ? "-fx-background-color: black;" : "");

                    // Każde kliknięcie przekazuje bieżący wiersz i datę do callbacku
                    // zdefiniowanego przez ScheduleManagementPane.
                    setOnMouseClicked(event -> onCellClicked.accept(row, date));

                    // Callback isSelected sprawdza, czy to właśnie ta komórka była ostatnio
                    // zaznaczona. Zaznaczona komórka otrzymuje niebieską ramkę.
                    if (isSelected.test(row, date)) {
                        setStyle(("-fx-background-color: "
                                + ("OFF".equals(state) ? "black" : "transparent")
                                + "; -fx-border-color: #2196f3; -fx-border-width: 2px;"));
                    }
                }
            });

            dayColumn.setPrefWidth(42);
            dayColumn.setMinWidth(42);
            dayColumn.setMaxWidth(42);
            dayColumn.setResizable(false);
            table.getColumns().add(dayColumn);
        }

        // Kolumna podsumowania wskazuje liczbę rzeczywiście przypisanych zmian.
        TableColumn<ScheduleRow, String> shiftCountColumn = new TableColumn<>("Liczba zmian");
        shiftCountColumn.setCellValueFactory(cell -> cell.getValue().shiftCountProperty());
        shiftCountColumn.setPrefWidth(100);
        shiftCountColumn.setMinWidth(100);
        shiftCountColumn.setMaxWidth(100);
        shiftCountColumn.setResizable(false);
        table.getColumns().add(shiftCountColumn);

        // Lista pracowników jest pobrana z harmonogramu, a następnie sortowana według
        // liczbowych identyfikatorów. Nieprawidłowe lub brakujące ID trafiają na koniec.
        List<Employee> employeesById = schedule.getEmployees().stream()
                .sorted(Comparator.comparingInt(ScheduleTableBuilder::numericEmployeeId)
                        .thenComparing(Employee::getId, Comparator.nullsLast(String::compareTo)))
                .toList();

        // Tworzymy jeden ScheduleRow dla każdego pracownika i przypisujemy do niego zmiany.
        Map<Employee, ScheduleRow> rowsByEmployee = createRows(schedule, employeesById, month);

        // Parametr loadSavedStates steruje odczytem ręcznych zmian z pliku JSON.
        if (loadSavedStates) {
            loadSavedStates(month, rowsByEmployee);
        }

        // Kolejność pracowników w tabeli musi być taka sama jak kolejność ID,
        // dlatego wiersze pobierane są ponownie na podstawie posortowanej listy.
        // FXCollections.observableArrayList() tworzy listę obserwowalną.
        // JavaFX może dzięki temu automatycznie odświeżać zawartość tabeli.
        table.setItems(FXCollections.observableArrayList(
                employeesById.stream().map(rowsByEmployee::get).toList()));

        table.setPrefWidth(180 + (42 * month.lengthOfMonth()) + 118);
        table.setMinWidth(table.getPrefWidth());
    }

    void configureDemandTable(GridPane table, YearMonth month,
                              Map<LocalDate, DailyShiftDemand> demands,
                              BiConsumer<LocalDate, DailyShiftDemand> onDemandChanged) {
        table.getChildren().clear();
        table.getColumnConstraints().clear();
        table.setHgap(0);
        table.setVgap(0);
        table.setPrefWidth(180 + (42 * month.lengthOfMonth()) + 118);
        table.setMinWidth(table.getPrefWidth());

        table.getColumnConstraints().add(new ColumnConstraints(180, 180, 180));
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            table.getColumnConstraints().add(new ColumnConstraints(42, 42, 42));
        }
        table.getColumnConstraints().add(
                new ColumnConstraints(100, 100, 100));
        table.getColumnConstraints().add(
                new ColumnConstraints(18, 18, 18));

        addDemandRow(table, 0, "Zmiany dzień", Shift.ShiftType.DAY, month, demands,
                onDemandChanged);
        addDemandRow(table, 1, "Zmiany noc", Shift.ShiftType.NIGHT, month, demands,
                onDemandChanged);

        Label summarySpacer = demandCell("");
        table.add(summarySpacer, month.lengthOfMonth() + 1, 0, 2, 1);
    }

    private void addDemandRow(GridPane table, int row, String label,
                              Shift.ShiftType shiftType, YearMonth month,
                              Map<LocalDate, DailyShiftDemand> demands,
                              BiConsumer<LocalDate, DailyShiftDemand> onDemandChanged) {
        table.add(demandCell(label), 0, row);
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            DailyShiftDemand demand = demands.get(date);
            if (demand == null) {
                throw new IllegalStateException("Brak zapotrzebowania dla daty " + date + ".");
            }

            int currentValue = demand.countFor(shiftType);
            TextField field = new TextField(Integer.toString(currentValue));
            field.setAlignment(Pos.CENTER);
            field.setPrefWidth(36);
            field.setMinWidth(36);
            field.setMaxWidth(36);
            field.setPadding(new Insets(1));
            field.setOnAction(event ->
                    commitDemandValue(field, date, shiftType, demands, onDemandChanged));
            field.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
                if (!isFocused) {
                    commitDemandValue(field, date, shiftType, demands, onDemandChanged);
                }
            });

            VBox cell = new VBox(field);
            cell.setAlignment(Pos.CENTER);
            cell.setPrefHeight(30);
            cell.setMinHeight(30);
            cell.setMaxHeight(30);
            cell.setStyle("-fx-border-color: #d3d3d3; -fx-alignment: center;");
            table.add(cell, day, row);
        }
    }

    private void commitDemandValue(TextField field, LocalDate date,
                                   Shift.ShiftType shiftType,
                                   Map<LocalDate, DailyShiftDemand> demands,
                                   BiConsumer<LocalDate, DailyShiftDemand> onDemandChanged) {
        DailyShiftDemand currentDemand = demands.get(date);
        int previousValue = currentDemand.countFor(shiftType);
        try {
            int value = Integer.parseInt(field.getText().trim());
            if (value < 0) {
                throw new NumberFormatException("negative");
            }
            field.setText(Integer.toString(value));
            if (value != previousValue) {
                onDemandChanged.accept(date, currentDemand.withCount(shiftType, value));
            }
        } catch (NumberFormatException exception) {
            AppDialogs.showInputError("Liczba zmian musi być nieujemną liczbą całkowitą.");
            field.setText(Integer.toString(previousValue));
        }
    }

    private Label demandCell(String text) {
        Label cell = new Label(text);
        cell.setPrefHeight(30);
        cell.setMinHeight(30);
        cell.setMaxHeight(30);
        cell.setAlignment(Pos.CENTER);
        cell.setPadding(new Insets(0, 8, 0, 8));
        return cell;
    }

    /**
     * Tworzy mapę wiązącą pracowników z ich wierszami tabeli.
     * Każdy wiersz jest osobnym obiektem widokowym i przechowuje stany D/N/OFF/"".
     */
    private Map<Employee, ScheduleRow> createRows(Schedule schedule, List<Employee> employees, YearMonth month) {
        Map<Employee, ScheduleRow> rowsByEmployee = new HashMap<>();

        // Najpierw tworzymy pusty wiersz dla każdego pracownika z przekazanej listy.
        for (Employee employee : employees) {
            rowsByEmployee.put(employee, new ScheduleRow(employee));
        }

        // Następnie przechodzimy przez wszystkie zmiany solvera i przypisujemy je do
        // odpowiadającego im pracownika, tylko jeśli pracownik nadal występuje w harmonogramie.
        for (Shift shift : schedule.getShifts()) {
            if (shift.getEmployee() != null && rowsByEmployee.containsKey(shift.getEmployee())) {
                rowsByEmployee.get(shift.getEmployee()).addShift(shift);
            }
        }

        // Dni wolne ustawione w konfiguracji pracownika są częścią modelu widoku.
        // Znaczniki OFF są wyliczane bezpośrednio dla wiersza pracownika, nie jako późniejsza
        // korekta przypisań solvera ani ręcznych stanów.
        for (Employee employee : employees) {
            ScheduleRow row = rowsByEmployee.get(employee);
            if (employee.getPresetDaysOff() == null) {
                continue;
            }
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                LocalDate date = month.atDay(day);
                if (isPresetDayOff(employee, date)) {
                    row.statesByDate.put(date, "OFF");
                }
            }
        }
        return rowsByEmployee;
    }

    /**
     * Odczytuje zapisane ręczne stany komórek z repozytorium.
     * Dane są przypisywane tylko dla dat należących do wskazanego miesiąca.
     */
    private void loadSavedStates(YearMonth month, Map<Employee, ScheduleRow> rowsByEmployee) {
        try {
            // Kluczem zewnętrznym jest miesiąc zapisany jako tekst, np. "2026-12".
            Map<String, String> states = scheduleRepository.load(month.toString());

            for (Map.Entry<Employee, ScheduleRow> entry : rowsByEmployee.entrySet()) {
                for (int day = 1; day <= month.lengthOfMonth(); day++) {
                    LocalDate date = month.atDay(day);

                    // stateKey() tworzy identyczny klucz co metoda zapisująca:
                    // "identyfikator pracownika|date".
                    String state = states.get(stateKey(entry.getKey(), date));

                    // Preset dnia wolnego jest bezwarunkowo nadrzędny wobec starego
                    // ręcznego zapisania zmiany D/N dla tej samej daty.
                    if (isPresetDayOff(entry.getKey(), date)) {
                        continue;
                    }

                    // Stan jest zapisywany w wierszu tylko, gdy istnieje dla tej pary
                    // pracownik/data. Zapisane wartości zazwyczaj mogą być D, N lub OFF.
                    if (state != null) {
                        entry.getValue().statesByDate.put(date, state);
                    }
                }
            }
        } catch (IOException exception) {
            // Błąd wejścia/wyjścia nie jest pomijany: użytkownik otrzymuje komunikat,
            // a pozostała część programu może nadal budować tabelę z danymi solvera.
            AppDialogs.showStorageError("Nie udało się wczytać grafiku.", exception);
        }
    }

    /**
     * Buduje wspólny klucz identyfikujący jedną komórkę tabeli.
     * Znak "|" rozdziela identyfikator pracownika od daty ISO, np. "12|2026-12-05".
     */
    static String stateKey(Employee employee, LocalDate date) {
        return employee.getId() + "|" + date;
    }

    /**
     * Sprawdza, czy data wypada w stałym dniu wolnym pracownika.
     * Tę metodę używają zarówno tworzenie widoku, jak i odczyt zapisanych stanów.
     */
    private static boolean isPresetDayOff(Employee employee, LocalDate date) {
        return employee.getPresetDaysOff() != null
                && employee.getPresetDaysOff().stream()
                        .anyMatch(preset -> preset != null
                                && preset.getDayOfWeek() == date.getDayOfWeek());
    }

    /**
     * Zwraca skrót dnia tygodnia używany w nagłówku tabeli.
     * Switch jest wyczerpujący dla wszystkich wartości enum DayOfWeek.
     */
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

    /**
     * Pomaga sortować pracowników według liczbowego ID.
     * Jeśli ID nie jest liczbą lub jest null, metoda zwraca maksymalną liczbę,
     * dzięki czemu taki pracownik trafia na koniec listy.
     */
    private static int numericEmployeeId(Employee employee) {
        try {
            return Integer.parseInt(employee.getId());
        } catch (NumberFormatException | NullPointerException exception) {
            return Integer.MAX_VALUE;
        }
    }
}
