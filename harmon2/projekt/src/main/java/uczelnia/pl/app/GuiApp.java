package uczelnia.pl.app;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.TabPane;
import javafx.stage.Stage;

public final class GuiApp extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("Harmonogram");
        stage.setScene(new Scene(new TabPane(), 800, 600));
        stage.show();
    }
}