package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

public class MapaController implements Navegador.ControladorVista {

    @FXML private Label lblUsuario;

    private AppContext contexto;
    private Navegador navegador;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;
        Usuario u = contexto.getSesionActual().getUsuario();
        lblUsuario.setText(u == null ? "Invitado" : u.getAlias());
    }

    @FXML
    private void alCerrarSesion() {
        contexto.getAuthService().cerrarSesion();
        navegador.irALogin();
    }
}
