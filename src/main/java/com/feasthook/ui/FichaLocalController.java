package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.EventoNoche;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/**
 * Controlador del panel lateral P-03 con el detalle de un local.
 */
public class FichaLocalController {

    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private Label lblNombre;
    @FXML private Label lblTipoYAforo;
    @FXML private Label lblDireccion;
    @FXML private Label lblEstado;
    @FXML private Label lblConsenso;
    @FXML private Label lblHorario;
    @FXML private Label lblPrecioOficial;
    @FXML private Label lblEvento;
    @FXML private Button btnReportar;
    @FXML private Button btnFavorito;
    @FXML private Label lblAviso;

    private AppContext contexto;
    private Navegador navegador;
    private Runnable alCerrarCallback;

    public void cargar(AppContext contexto, Navegador navegador, Local local, Runnable alCerrarCallback) {
        this.contexto = contexto;
        this.navegador = navegador;
        this.alCerrarCallback = alCerrarCallback;

        ZonedDateTime ahora = ZonedDateTime.now(contexto.getReloj());

        lblNombre.setText(local.getNombre());
        lblTipoYAforo.setText(local.getTipo().getEtiqueta() + " · Aforo legal: " + local.getAforoLegal());
        lblDireccion.setText(local.getDireccion());

        Optional<Horario> horarioOpt = contexto.getLocalService().horarioVigente(local.getId(), ahora);
        boolean abierto = contexto.getLocalService().estaAbierto(local, ahora);

        if (abierto) {
            lblEstado.setText("Abierto");
            lblEstado.getStyleClass().setAll("badge-estado", "badge-abierto");
        } else {
            lblEstado.setText(horarioOpt.isPresent() ? "Cerrado" : "Cerrado · Horario no publicado");
            lblEstado.getStyleClass().setAll("badge-estado", "badge-cerrado");
        }

        lblConsenso.setText("Sin datos suficientes (disponible en Fase 3)");

        if (horarioOpt.isPresent()) {
            Horario h = horarioOpt.get();
            lblHorario.setText(h.getApertura().format(HORA_FMT) + " – " + h.getCierre().format(HORA_FMT));
        } else {
            lblHorario.setText("Horario no publicado para esta noche");
        }

        Optional<TramoPrecio> tramoOpt = contexto.getLocalService().tramoVigente(local.getId(), ahora);
        if (tramoOpt.isPresent()) {
            TramoPrecio t = tramoOpt.get();
            String consumiciones = t.getConsumicionesIncluidas() == 1
                    ? "1 consumición"
                    : t.getConsumicionesIncluidas() + " consumiciones";
            lblPrecioOficial.setText(String.format("%.2f € (%s) · %s–%s",
                    t.getPrecioEntrada(),
                    consumiciones,
                    t.getInicio().format(HORA_FMT),
                    t.getFin().format(HORA_FMT)));
        } else {
            lblPrecioOficial.setText(abierto ? "Sin tramo publicado para esta hora" : "Local cerrado ahora mismo");
        }

        List<EventoNoche> eventos = contexto.getLocalService().eventosDeLaNoche(local.getId(), ahora);
        if (eventos.isEmpty()) {
            lblEvento.setText("Sin eventos anunciados para esta noche");
        } else {
            StringBuilder sb = new StringBuilder();
            for (EventoNoche ev : eventos) {
                if (!sb.isEmpty()) {
                    sb.append("\n");
                }
                sb.append("• ").append(ev.getTitulo());
                if (ev.getDescripcion() != null && !ev.getDescripcion().isBlank()) {
                    sb.append(": ").append(ev.getDescripcion());
                }
            }
            lblEvento.setText(sb.toString());
        }

        configurarBotonesSegunRol();
    }

    private void configurarBotonesSegunRol() {
        Usuario u = contexto.getSesionActual().getUsuario();
        // CL-17 / RN-01.6: un promotor no puede reportar, la opción no aparece en su interfaz
        if (u != null && u.getRol() == Rol.PROMOTOR) {
            btnReportar.setVisible(false);
            btnReportar.setManaged(false);
            btnFavorito.setVisible(false);
            btnFavorito.setManaged(false);
        }
    }

    @FXML
    private void alReportar() {
        if (contexto.getSesionActual().esInvitado()) {
            navegador.irALogin();
            return;
        }
        mostrarAviso("El envío de reportes se activa en la Fase 3.");
    }

    @FXML
    private void alFavorito() {
        if (contexto.getSesionActual().esInvitado()) {
            navegador.irALogin();
            return;
        }
        mostrarAviso("La gestión de favoritos y alertas se activa en la Fase 5.");
    }

    @FXML
    private void alCerrar() {
        if (alCerrarCallback != null) {
            alCerrarCallback.run();
        }
    }

    private void mostrarAviso(String texto) {
        lblAviso.setText(texto);
        lblAviso.setVisible(true);
        lblAviso.setManaged(true);
    }
}
