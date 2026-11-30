package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

/**
 * Gestiona la navegación entre pantallas cargando sus FXML e inyectando AppContext.
 */
public class Navegador {

    private static final String CSS_OSCURO = "/css/oscuro.css";

    private final Stage ventana;
    private final AppContext contexto;

    public Navegador(Stage ventana, AppContext contexto) {
        this.ventana = ventana;
        this.contexto = contexto;
    }

    public void irALogin() {
        cargar("/fxml/login.fxml", "FeastHook · Iniciar sesión");
    }

    public void irAMapa() {
        cargar("/fxml/mapa.fxml", "FeastHook · Mapa de Sevilla");
    }

    public void irAMiActividad() {
        cargar("/fxml/mi_actividad.fxml", "FeastHook · Mi actividad");
    }

    public void irASimulador() {
        cargar("/fxml/simulador.fxml", "FeastHook · Simulador de noche");
    }

    public void irSegunRol(Usuario usuario) {
        if (usuario == null || usuario.getRol() == Rol.USUARIO) {
            irAMapa();
            return;
        }
        if (usuario.getRol() == Rol.PROMOTOR) {
            cargar("/fxml/promotor.fxml", "FeastHook · Panel del promotor");
            return;
        }
        cargar("/fxml/admin.fxml", "FeastHook · Panel de administración");
    }

    private <T> T cargar(String rutaFxml, String titulo) {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    getClass().getResource(rutaFxml), "No se encuentra " + rutaFxml));
            Parent raiz = loader.load();
            Object controlador = loader.getController();
            if (controlador instanceof ControladorVista cv) {
                cv.inicializar(contexto, this);
            }

            Scene escena = ventana.getScene();
            if (escena == null) {
                escena = new Scene(raiz, 1200, 800);
                escena.getStylesheets().add(Objects.requireNonNull(
                        getClass().getResource(CSS_OSCURO)).toExternalForm());
                ventana.setScene(escena);
            } else {
                escena.setRoot(raiz);
            }
            ventana.setTitle(titulo);
            return loader.getController();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo cargar la vista " + rutaFxml, e);
        }
    }

    public interface ControladorVista {
        void inicializar(AppContext contexto, Navegador navegador);
    }
}
