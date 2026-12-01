package uczelnia.pl.app;

import java.io.IOException;

import javafx.scene.control.Alert;

// Shared error dialogs for the app.
final class AppDialogs{

    private AppDialogs(){}
    
    // Shows an error when employee input is invalid.
    static void showInputError(String message){
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Niepoprawne dane pracownika");
        alert.setHeaderText("Nie mozna zapisac pracownika");
        alert.setContentText(message);  
        alert.showAndWait();
    }

    // Shows an error when saving data fails.
    static void showStorageError(String message, IOException exception){
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Blad zapisu danych");
        alert.setHeaderText(message);
        alert.setContentText(message);
        alert.showAndWait();
    }

}