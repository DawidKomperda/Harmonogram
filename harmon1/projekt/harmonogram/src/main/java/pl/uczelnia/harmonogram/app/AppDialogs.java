package pl.uczelnia.harmonogram.app;

import java.io.IOException;

import javafx.scene.control.Alert;

/**
 * Shared alert dialogs keep user-facing error presentation consistent across screens.
 */
final class AppDialogs {

    private AppDialogs() {
    }

    static void showInputError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Niepoprawne dane pracownika");
        alert.setHeaderText("Nie można zapisać pracownika");
        alert.setContentText(message);
        alert.showAndWait();
    }

    static void showScheduleWarning(String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle("Zapotrzebowanie a cele zmian");
        alert.setHeaderText("Suma celów pracowników jest niższa od zapotrzebowania");
        alert.setContentText(message);
        alert.showAndWait();
    }

    static void showStorageError(String message, IOException exception) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Błąd zapisu danych");
        alert.setHeaderText(message);
        alert.setContentText(exception.getMessage());
        alert.showAndWait();
    }
}
