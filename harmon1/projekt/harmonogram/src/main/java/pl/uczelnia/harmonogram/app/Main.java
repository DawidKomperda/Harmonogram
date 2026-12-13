package pl.uczelnia.harmonogram.app;

import javafx.application.Application;

/**
 * Application entry point. All application setup and screen composition lives in {@link GuiApp}.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        Application.launch(GuiApp.class, args);
    }
}

