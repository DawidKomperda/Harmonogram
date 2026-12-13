package pl.uczelnia.harmonogram.app;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;
import java.util.function.BiConsumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import pl.uczelnia.harmonogram.domain.DailyShiftDemand;
import pl.uczelnia.harmonogram.domain.Employee;
import pl.uczelnia.harmonogram.domain.Shift;

/**
 * Builds the editable monthly shift-demand grid and employee quota controls.
 */
final class ScheduleSettingsBuilder {

    VBox configureQuotaTable(MonthlyShiftQuotas quotas,
                             BiConsumer<Employee.ContractType, Integer> onQuotaChanged) {
        HBox quotaFields = new HBox(12);
        addTypeQuotaField(quotaFields, "Pełny etat", Employee.ContractType.FULL_TIME,
                quotas, onQuotaChanged);
        addTypeQuotaField(quotaFields, "3/4 etatu", Employee.ContractType.THREE_QUARTERS,
                quotas, onQuotaChanged);
        addTypeQuotaField(quotaFields, "1/2 etatu", Employee.ContractType.PART_TIME,
                quotas, onQuotaChanged);
        addTypeQuotaField(quotaFields, "1/4 etatu", Employee.ContractType.ONE_QUARTER,
                quotas, onQuotaChanged);
        VBox section = new VBox(4, new Label("Miesięczny limit zmian etatowych:"), quotaFields);
        section.setPadding(new Insets(6, 8, 6, 8));
        return section;
    }

    void configureDemandTable(GridPane table, YearMonth month,
                              Map<LocalDate, DailyShiftDemand> demands,
                              BiConsumer<LocalDate, DailyShiftDemand> onDemandChanged) {
        table.getChildren().clear();
        table.getColumnConstraints().clear();
        table.setHgap(0);
        table.setVgap(0);
        table.setPrefWidth(180 + 76 + (42 * month.lengthOfMonth()) + 118);
        table.setMinWidth(table.getPrefWidth());

        table.getColumnConstraints().add(new ColumnConstraints(180, 180, 180));
        table.getColumnConstraints().add(new ColumnConstraints(76, 76, 76));
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            table.getColumnConstraints().add(new ColumnConstraints(42, 42, 42));
        }
        table.getColumnConstraints().add(new ColumnConstraints(100, 100, 100));
        table.getColumnConstraints().add(new ColumnConstraints(18, 18, 18));

        addDemandRow(table, 0, "Zmiany dzień", Shift.ShiftType.DAY, month, demands,
                onDemandChanged);
        addDemandRow(table, 1, "Zmiany noc", Shift.ShiftType.NIGHT, month, demands,
                onDemandChanged);

        int dayTotal = demands.values().stream().mapToInt(DailyShiftDemand::dayCount).sum();
        int nightTotal = demands.values().stream().mapToInt(DailyShiftDemand::nightCount).sum();
        VBox demandTotals = new VBox(
                new Label("Dniówki: " + dayTotal),
                new Label("Nocki: " + nightTotal),
                new Label("Razem: " + (dayTotal + nightTotal)));
        demandTotals.setAlignment(Pos.CENTER_LEFT);
        demandTotals.setPadding(new Insets(2, 4, 2, 4));
        demandTotals.setStyle("-fx-font-size: 11px;");
        table.add(demandTotals, month.lengthOfMonth() + 2, 0, 2, 2);
    }

    private void addTypeQuotaField(HBox fields, String label,
                                   Employee.ContractType contractType,
                                   MonthlyShiftQuotas quotas,
                                   BiConsumer<Employee.ContractType, Integer> onQuotaChanged) {
        Label name = new Label(label);
        TextField field = new TextField(
                Integer.toString(quotas.getEmployeeTypeTargets().get(contractType)));
        field.setAlignment(Pos.CENTER);
        field.setPrefWidth(48);
        field.setMinWidth(48);
        field.setMaxWidth(48);
        field.setOnAction(event ->
                commitTypeQuota(field, contractType, quotas, onQuotaChanged));
        field.focusedProperty().addListener((observable, wasFocused, isFocused) -> {
            if (!isFocused) {
                commitTypeQuota(field, contractType, quotas, onQuotaChanged);
            }
        });
        fields.getChildren().add(new HBox(4, name, field));
    }

    private void commitTypeQuota(TextField field, Employee.ContractType contractType,
                                 MonthlyShiftQuotas quotas,
                                 BiConsumer<Employee.ContractType, Integer> onQuotaChanged) {
        int previousValue = quotas.getEmployeeTypeTargets().get(contractType);
        try {
            int value = Integer.parseInt(field.getText().trim());
            if (value < 0) {
                throw new NumberFormatException("negative");
            }
            field.setText(Integer.toString(value));
            if (value != previousValue) {
                onQuotaChanged.accept(contractType, value);
            }
        } catch (NumberFormatException exception) {
            AppDialogs.showInputError("Liczba zmian musi być nieujemną liczbą całkowitą.");
            field.setText(Integer.toString(previousValue));
        }
    }

    private void addDemandRow(GridPane table, int row, String label,
                              Shift.ShiftType shiftType, YearMonth month,
                              Map<LocalDate, DailyShiftDemand> demands,
                              BiConsumer<LocalDate, DailyShiftDemand> onDemandChanged) {
        table.add(demandCell(label), 0, row, 2, 1);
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
            table.add(cell, day + 1, row);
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
}
