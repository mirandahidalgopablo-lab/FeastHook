package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;

/**
 * Controlador de la pantalla P-01 (inicio de sesión, registro y acceso como invitado).
 */
public class LoginController implements Navegador.ControladorVista {

    @FXML private TabPane pestanas;
    @FXML private TextField campoLoginEmail;
    @FXML private PasswordField campoLoginPassword;
    @FXML private TextField campoRegAlias;
    @FXML private TextField campoRegEmail;
    @FXML private PasswordField campoRegPassword;
    @FXML private PasswordField campoRegRepetir;
    @FXML private Label lblMensaje;

    private AppContext contexto;
    private Navegador navegador;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;
        pestanas.getSelectionModel().selectedItemProperty().addListener((obs, a, b) -> limpiarMensaje());
    }

    @FXML
    private void alIniciarSesion() {
        limpiarMensaje();
        try {
            contexto.setModoPrueba(false);
            Usuario usuario = contexto.getAuthService().iniciarSesion(
                    campoLoginEmail.getText(),
                    campoLoginPassword.getText());
            navegador.irSegunRol(usuario);
        } catch (ReglaNegocioException e) {
            mostrarError(e.getMessage());
        } catch (PersistenciaException e) {
            mostrarError("No se ha podido conectar con la base de datos");
        }
    }

    @FXML
    private void alEntrarModoPrueba() {
        limpiarMensaje();
        try {
            contexto.setModoPrueba(true);
            String email = campoLoginEmail.getText() != null && !campoLoginEmail.getText().isBlank()
                    ? campoLoginEmail.getText().trim()
                    : "pablo@feasthook.es";
            String pass = campoLoginPassword.getText() != null && !campoLoginPassword.getText().isBlank()
                    ? campoLoginPassword.getText()
                    : "1234";
            Usuario usuario = contexto.getAuthService().iniciarSesion(email, pass);
            contexto.getSesionActual().establecerUbicacion(new Coordenada(37.3992, -5.9936), 15.0);
            navegador.irAMapa();
        } catch (ReglaNegocioException e) {
            contexto.setModoPrueba(false);
            mostrarError(e.getMessage());
        } catch (PersistenciaException e) {
            contexto.setModoPrueba(false);
            mostrarError("No se ha podido conectar con la base de datos");
        }
    }

    @FXML
    private void alRegistrarse() {
        limpiarMensaje();
        String pass = campoRegPassword.getText();
        String rep = campoRegRepetir.getText();
        if (pass == null || !pass.equals(rep)) {
            mostrarError("Las contraseñas no coinciden");
            return;
        }
        try {
            contexto.getAuthService().registrar(
                    campoRegAlias.getText(),
                    campoRegEmail.getText(),
                    pass);
            Usuario usuario = contexto.getAuthService().iniciarSesion(
                    campoRegEmail.getText(),
                    pass);
            navegador.irSegunRol(usuario);
        } catch (ReglaNegocioException e) {
            mostrarError(e.getMessage());
        } catch (PersistenciaException e) {
            mostrarError("No se ha podido completar el registro en la base de datos");
        }
    }

    @FXML
    private void alEntrarInvitado() {
        contexto.setModoPrueba(false);
        contexto.getAuthService().cerrarSesion();
        navegador.irAMapa();
    }

    private void mostrarError(String texto) {
        lblMensaje.getStyleClass().setAll("error-label");
        lblMensaje.setText(texto);
        lblMensaje.setVisible(true);
        lblMensaje.setManaged(true);
    }

    private void limpiarMensaje() {
        lblMensaje.setVisible(false);
        lblMensaje.setManaged(false);
    }
}
