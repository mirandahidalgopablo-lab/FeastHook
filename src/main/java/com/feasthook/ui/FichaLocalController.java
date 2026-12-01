package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EventoNoche;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.NivelAforo;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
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
    @FXML private Button btnVerReportes;
    @FXML private Label lblAviso;

    private AppContext contexto;
    private Navegador navegador;
    private Local local;
    private Runnable alCerrarCallback;

    public void cargar(AppContext contexto, Navegador navegador, Local local, Runnable alCerrarCallback) {
        this.contexto = contexto;
        this.navegador = navegador;
        this.local = local;
        this.alCerrarCallback = alCerrarCallback;

        ZonedDateTime ahora = contexto.getSimuladorNoche().isEnEjecucion()
                && contexto.getSimuladorNoche().getRelojActivo() != null
                ? contexto.getSimuladorNoche().getRelojActivo().ahoraZoned()
                : ZonedDateTime.now(contexto.getReloj());

        lblNombre.setText(local.getNombre());
        lblTipoYAforo.setText(local.getTipo().getEtiqueta() + " · Aforo legal: " + local.getAforoLegal());
        lblDireccion.setText(local.getDireccion());

        Optional<Horario> horarioOpt = contexto.getLocalService().horarioVigente(local.getId(), ahora);
        boolean abierto = contexto.getLocalService().estaAbierto(local, ahora);

        if (abierto) {
            boolean enPrueba = contexto.getSesionActual().isModoPrueba();
            lblEstado.setText(enPrueba ? "Abierto · Modo prueba" : "Abierto");
            lblEstado.getStyleClass().setAll("badge-estado", enPrueba ? "badge-prueba" : "badge-abierto");
        } else {
            lblEstado.setText(horarioOpt.isPresent() ? "Cerrado" : "Cerrado · Horario no publicado");
            lblEstado.getStyleClass().setAll("badge-estado", "badge-cerrado");
        }

        actualizarConsenso(abierto);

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

    private void actualizarConsenso(boolean abierto) {
        EstadoLocal estado = contexto.getSimuladorNoche().isEnEjecucion()
                ? contexto.getSimuladorNoche().getEstadosEnVivo()
                        .getOrDefault(local.getId(), EstadoLocal.sinDatos(0, 0))
                : contexto.getReporteService().calcularEstadoActual(local.getId());
        if (!estado.suficiente()) {
            lblConsenso.setText("Sin datos suficientes");
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (!abierto) {
            sb.append("(Local cerrado · últimos datos antes del cierre)\n");
        }
        if (estado.nivelAforo() != null) {
            sb.append("Aforo: ").append(NivelAforo.desdeNivel(estado.nivelAforo()).textoFicha()).append("\n");
        }
        if (estado.colaMin() != null) {
            sb.append("Cola: ").append(estado.colaMin()).append(" min\n");
        }
        if (estado.precioEntrada() != null) {
            sb.append(String.format("Entrada reportada: %.2f €\n", estado.precioEntrada()));
        }
        if (estado.precioCopa() != null) {
            sb.append(String.format("Copa reportada: %.2f €\n", estado.precioCopa()));
        }
        long pct = Math.round(estado.fiabilidad() * 100);
        sb.append(estado.nReportes()).append(estado.nReportes() == 1 ? " reporte" : " reportes")
                .append(" · fiabilidad ").append(pct).append(" %");
        lblConsenso.setText(sb.toString());
    }

    private void configurarBotonesSegunRol() {
        Usuario u = contexto.getSesionActual().getUsuario();
        // CL-17 / RN-01.6: un promotor no puede reportar, la opción no aparece en su interfaz
        if (u != null && u.getRol() == Rol.PROMOTOR) {
            btnReportar.setVisible(false);
            btnReportar.setManaged(false);
            btnFavorito.setVisible(false);
            btnFavorito.setManaged(false);
            btnVerReportes.setVisible(false);
            btnVerReportes.setManaged(false);
            return;
        }
        if (u != null) {
            boolean fav = contexto.getFavoritoService().esFavorito(u.getId(), local.getId());
            btnFavorito.setText(fav ? "★ Favorito" : "☆ Favorito");
        } else {
            btnFavorito.setText("☆ Favorito");
        }
    }

    @FXML
    private void alReportar() {
        if (contexto.getSesionActual().esInvitado()) {
            navegador.irALogin();
            return;
        }
        asegurarUbicacionEnModoPrueba();
        if (contexto.getSesionActual().getUbicacionSimulada() == null) {
            mostrarAviso("Primero pulsa 'Fijar mi ubicación' en la barra superior y pincha en el mapa.");
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    getClass().getResource("/fxml/reportar.fxml"), "No se encuentra /fxml/reportar.fxml"));
            Parent raiz = loader.load();

            Stage dialogo = new Stage();
            dialogo.initModality(Modality.APPLICATION_MODAL);
            dialogo.initOwner(btnReportar.getScene().getWindow());
            dialogo.setTitle("Reportar · " + local.getNombre());

            ReporteController ctrl = loader.getController();
            ctrl.configurar(contexto, local, dialogo,
                    () -> cargar(contexto, navegador, local, alCerrarCallback));

            Scene escena = new Scene(raiz);
            escena.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/css/oscuro.css")).toExternalForm());
            dialogo.setScene(escena);
            dialogo.setResizable(false);
            dialogo.showAndWait();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir el diálogo de reporte", e);
        }
    }

    @FXML
    private void alFavorito() {
        if (contexto.getSesionActual().esInvitado()) {
            navegador.irALogin();
            return;
        }
        boolean ahoraFavorito = contexto.getFavoritoService().alternar(
                contexto.getSesionActual().getUsuario(), local.getId());
        btnFavorito.setText(ahoraFavorito ? "★ Favorito" : "☆ Favorito");
        mostrarAviso(ahoraFavorito ? "Local añadido a tus favoritos." : "Local quitado de tus favoritos.");
    }

    @FXML
    private void alVerReportes() {
        if (contexto.getSesionActual().esInvitado()) {
            navegador.irALogin();
            return;
        }
        asegurarUbicacionEnModoPrueba();
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    getClass().getResource("/fxml/reportes_recientes.fxml"),
                    "No se encuentra /fxml/reportes_recientes.fxml"));
            Parent raiz = loader.load();

            Stage dialogo = new Stage();
            dialogo.initModality(Modality.APPLICATION_MODAL);
            dialogo.initOwner(btnVerReportes.getScene().getWindow());
            dialogo.setTitle("Reportes · " + local.getNombre());

            ReportesRecientesController ctrl = loader.getController();
            ctrl.configurar(contexto, local, dialogo,
                    () -> cargar(contexto, navegador, local, alCerrarCallback));

            Scene escena = new Scene(raiz);
            escena.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/css/oscuro.css")).toExternalForm());
            dialogo.setScene(escena);
            dialogo.showAndWait();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir la lista de reportes recientes", e);
        }
    }

    @FXML
    private void alCerrar() {
        if (alCerrarCallback != null) {
            alCerrarCallback.run();
        }
    }

    private void asegurarUbicacionEnModoPrueba() {
        if (!contexto.getSesionActual().isModoPrueba() || local == null || local.getUbicacion() == null) {
            return;
        }
        var actual = contexto.getSesionActual().getUbicacionSimulada();
        if (actual == null || actual.distanciaMetros(local.getUbicacion()) > 150.0) {
            contexto.getSesionActual().establecerUbicacion(local.getUbicacion(), 15.0);
        }
    }

    private void mostrarAviso(String texto) {
        lblAviso.setText(texto);
        lblAviso.setVisible(true);
        lblAviso.setManaged(true);
    }
}
