package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Label;

/**
 * Vista provisional de los paneles P-08 (Promotor) y P-09 (Admin) hasta la Fase 5.
 */
public class PanelPlaceholderController implements Navegador.ControladorVista {

    @FXML private Label lblTitulo;
    @FXML private Label lblUsuario;
    @FXML private Label lblDetalle;

    private AppContext contexto;
    private Navegador navegador;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;
        Usuario u = contexto.getSesionActual().getUsuario();
        if (u != null) {
            lblUsuario.setText("Sesión iniciada como " + u.getAlias() + " (" + u.getRol() + ")");
        }
    }

    public void configurarParaRol(Rol rol) {
        if (rol == Rol.PROMOTOR) {
            lblTitulo.setText("Panel del promotor (P-08)");
            lblDetalle.setText("La gestión de horarios, tramos de precio y eventos estará disponible en la Fase 5. "
                    + "Mientras tanto puedes consultar el mapa en modo lectura.");
        } else {
            lblTitulo.setText("Panel de administración (P-09)");
            lblDetalle.setText("La gestión de locales, moderación de reportes y simulaciones estará disponible en las Fases 5 y 6. "
                    + "Mientras tanto puedes consultar el mapa.");
        }
    }

    @FXML
    private void alVerMapa() {
        navegador.irAMapa();
    }

    @FXML
    private void alCerrarSesion() {
        contexto.getAuthService().cerrarSesion();
        navegador.irALogin();
    }
}
