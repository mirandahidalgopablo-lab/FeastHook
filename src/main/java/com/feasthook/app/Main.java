package com.feasthook.app;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class Main extends Application {

    private static final double ANCHO = 1200;
    private static final double ALTO = 800;

    private AppContext contexto;

    @Override
    public void start(Stage ventana) {
        contexto = new AppContext();

        // Prueba temporal de la fase 1: comprobar lectura de MySQL al arrancar (se retira en la fase 2)
        int totalLocales = contexto.getLocalRepository().listarActivos().size();
        System.out.println(totalLocales + " locales cargados");

        BorderPane raiz = new BorderPane();

        Scene escena = new Scene(raiz, ANCHO, ALTO);
        escena.getStylesheets().add(getClass().getResource("/css/oscuro.css").toExternalForm());

        ventana.setTitle("FeastHook");
        ventana.setScene(escena);
        ventana.show();
    }

    @Override
    public void stop() {
        if (contexto != null) {
            contexto.cerrar();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
