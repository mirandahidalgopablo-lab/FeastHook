package com.feasthook.app;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class Main extends Application {

    private static final double ANCHO = 1200;
    private static final double ALTO = 800;

    @Override
    public void start(Stage ventana) {
        BorderPane raiz = new BorderPane();

        Scene escena = new Scene(raiz, ANCHO, ALTO);
        escena.getStylesheets().add(getClass().getResource("/css/oscuro.css").toExternalForm());

        ventana.setTitle("FeastHook");
        ventana.setScene(escena);
        ventana.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
