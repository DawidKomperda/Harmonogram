package pl.uczelnia.harmonogram.app;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;

import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;

/**
 * Builds the month-wide day/night staffing controls and retains their values between refreshes.
 */
final class ShiftRequirementGrid {

    private final Map<LocalDate, Integer> dayShiftCounts = new HashMap<>();
    private final Map<LocalDate, Integer> nightShiftCounts = new HashMap<>();

    Map<LocalDate, Integer> dayShiftCounts() {
        return dayShiftCounts;
    }

    Map<LocalDate, Integer> nightShiftCounts() {
        return nightShiftCounts;
    }

    GridPane create(YearMonth month) {
        ensureRequirements(month);
        GridPane grid = new GridPane();
        grid.setHgap(2);
        grid.setVgap(2);
        grid.getColumnConstraints().add(new ColumnConstraints(85));
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            grid.getColumnConstraints().add(new ColumnConstraints(48, 48, 48));
        }

        Label dayLabel = new Label();
        Label nightLabel = new Label();
        updateLabels(dayLabel, nightLabel, month);
        grid.add(dayLabel, 0, 0);
        grid.add(nightLabel, 0, 1);

        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            grid.add(new Label(String.valueOf(day)), day, 2);
            grid.add(requirementSpinner(dayShiftCounts, date,
                    () -> updateLabels(dayLabel, nightLabel, month)), day, 0);
            grid.add(requirementSpinner(nightShiftCounts, date,
                    () -> updateLabels(dayLabel, nightLabel, month)), day, 1);
        }
        return grid;
    }

    private Spinner<Integer> requirementSpinner(Map<LocalDate, Integer> counts, LocalDate date,
                                                Runnable onValueChanged) {
        Spinner<Integer> spinner = new Spinner<>();
        spinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(
                0, 99, counts.getOrDefault(date, 0)));
        spinner.setPrefWidth(48);
        spinner.setMinWidth(48);
        spinner.setEditable(false);
        spinner.getValueFactory().valueProperty().addListener(
                (observable, oldValue, newValue) -> {
                    counts.put(date, newValue);
                    onValueChanged.run();
                });
        return spinner;
    }

    private void updateLabels(Label dayLabel, Label nightLabel, YearMonth month) {
        int dayTotal = 0;
        int nightTotal = 0;
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            dayTotal += dayShiftCounts.getOrDefault(date, 3);
            nightTotal += nightShiftCounts.getOrDefault(date, 2);
        }
        dayLabel.setText("Dniówki (" + dayTotal + ")");
        nightLabel.setText("Nocki (" + nightTotal + ")");
    }

    private void ensureRequirements(YearMonth month) {
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate date = month.atDay(day);
            dayShiftCounts.putIfAbsent(date, 3);
            nightShiftCounts.putIfAbsent(date, 2);
        }
    }
}
