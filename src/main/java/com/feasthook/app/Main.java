package com.feasthook.app;

import com.feasthook.ui.Navegador;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

public class Main extends Application {

    private static final double ANCHO = 1200;
    private static final double ALTO = 800;

    private AppContext contexto;

    @Override
    public void start(Stage ventana) {
        ventana.setTitle("FeastHook");
        iniciarAplicacion(ventana);
        ventana.show();
    }

    private void iniciarAplicacion(Stage ventana) {
        try {
            if (contexto != null) {
                contexto.cerrar();
            }
            contexto = new AppContext();
            contexto.getPlanificador().iniciar();
            Navegador navegador = new Navegador(ventana, contexto);
            navegador.irALogin();
        } catch (Exception e) {
            mostrarPantallaError(ventana, e.getMessage());
        }
    }

    // CL-29: si la base de datos o la configuración fallan al arrancar, no se cierra de golpe
    private void mostrarPantallaError(Stage ventana, String detalle) {
        VBox caja = new VBox(14);
        caja.setAlignment(Pos.CENTER);
        caja.setPadding(new Insets(32));

        Label titulo = new Label("No se ha podido iniciar FeastHook");
        titulo.getStyleClass().add("titulo-seccion");

        Label mensaje = new Label(detalle != null ? detalle : "Comprueba que MySQL está en marcha.");
        mensaje.getStyleClass().add("error-label");
        mensaje.setWrapText(true);

        Button reintentar = new Button("Reintentar");
        reintentar.getStyleClass().add("boton-primario");
        reintentar.setOnAction(ev -> iniciarAplicacion(ventana));

        caja.getChildren().addAll(titulo, mensaje, reintentar);

        Scene escena = new Scene(caja, ANCHO, ALTO);
        escena.getStylesheets().add(getClass().getResource("/css/oscuro.css").toExternalForm());
        ventana.setScene(escena);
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
