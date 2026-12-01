package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.Instant;
import java.util.List;

/**
 * Controlador de la pantalla P-05: lista de reportes recientes sin alias (RNF-03)
 * con botones para confirmar o desmentir (CU-06, RN-04).
 */
public class ReportesRecientesController {

    @FXML private Label lblTitulo;
    @FXML private ListView<Reporte> listaReportes;
    @FXML private Label lblMensaje;

    private AppContext contexto;
    private Local local;
    private Stage ventanaDialogo;
    private Runnable alCambiarCallback;

    public void configurar(AppContext contexto, Local local, Stage ventanaDialogo, Runnable alCambiarCallback) {
        this.contexto = contexto;
        this.local = local;
        this.ventanaDialogo = ventanaDialogo;
        this.alCambiarCallback = alCambiarCallback;

        lblTitulo.setText("Reportes recientes · " + local.getNombre());
        configurarCeldas();
        cargarReportes();
    }

    private void configurarCeldas() {
        listaReportes.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Reporte r, boolean empty) {
                super.updateItem(r, empty);
                if (empty || r == null) {
                    setGraphic(null);
                    return;
                }
                setGraphic(crearFilaReporte(r));
            }
        });
    }

    private HBox crearFilaReporte(Reporte r) {
        Instant ahora = contexto.getReloj().instant();
        long mins = Math.max(0, Math.round(r.edadMinutos(ahora)));
        double saldo = contexto.getVotoService().calcularSaldo(r.getId());

        Label cabecera = new Label(String.format("Hace %d min · %s · Saldo votos: %+.2f",
                mins, r.getEstado().name(), saldo));
        cabecera.getStyleClass().add("etiqueta-campo");

        Label valores = new Label(formatearValores(r));
        valores.getStyleClass().add("subtitulo");
        valores.setWrapText(true);

        VBox info = new VBox(4, cabecera, valores);
        HBox.setHgrow(info, Priority.ALWAYS);

        Button btnConfirmar = new Button("👍");
        btnConfirmar.getStyleClass().add("boton-secundario");
        btnConfirmar.setOnAction(e -> emitirVoto(r.getId(), true));

        Button btnDesmentir = new Button("👎");
        btnDesmentir.getStyleClass().add("boton-secundario");
        btnDesmentir.setOnAction(e -> emitirVoto(r.getId(), false));

        Usuario actual = contexto.getSesionActual().getUsuario();
        boolean esPropio = actual != null && r.getUsuarioId().equals(actual.getId());
        boolean yaVotado = actual != null && contexto.getVotoService().yaVoto(r.getId(), actual.getId());
        boolean resuelto = r.getEstado() == EstadoReporte.CONSENSUADO
                || r.getEstado() == EstadoReporte.DESCARTADO;

        if (esPropio || yaVotado || resuelto) {
            btnConfirmar.setDisable(true);
            btnDesmentir.setDisable(true);
        }

        Region espacio = new Region();
        HBox.setHgrow(espacio, Priority.SOMETIMES);
        HBox fila = new HBox(10, info, btnConfirmar, btnDesmentir);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    private String formatearValores(Reporte r) {
        StringBuilder sb = new StringBuilder();
        if (r.getNivelAforo() != null) {
            sb.append("Aforo ").append(r.getNivelAforo()).append("/5");
        }
        if (r.getColaMin() != null) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append("Cola ").append(r.getColaMin()).append(" min");
        }
        if (r.getPrecioEntrada() != null) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(String.format("Entrada %.2f €", r.getPrecioEntrada()));
        }
        if (r.getPrecioCopa() != null) {
            if (!sb.isEmpty()) sb.append(" · ");
            sb.append(String.format("Copa %.2f €", r.getPrecioCopa()));
        }
        return sb.toString();
    }

    private void emitirVoto(long reporteId, boolean confirma) {
        limpiarMensaje();
        if (contexto.getSesionActual().isModoPrueba() && local != null && local.getUbicacion() != null) {
            var actual = contexto.getSesionActual().getUbicacionSimulada();
            if (actual == null || actual.distanciaMetros(local.getUbicacion()) > 150.0) {
                contexto.getSesionActual().establecerUbicacion(local.getUbicacion(), 15.0);
            }
        }
        try {
            contexto.getVotoService().votar(
                    contexto.getSesionActual().getUsuario(),
                    reporteId,
                    contexto.getSesionActual().getUbicacionSimulada(),
                    contexto.getSesionActual().getPrecisionMetros(),
                    confirma
            );
            mostrarMensaje(confirma ? "Confirmación registrada." : "Desmentido registrado.", false);
            cargarReportes();
            if (alCambiarCallback != null) {
                alCambiarCallback.run();
            }
        } catch (ReglaNegocioException e) {
            mostrarMensaje(e.getMessage(), true);
            cargarReportes();
        } catch (PersistenciaException e) {
            mostrarMensaje("Error de base de datos al registrar el voto.", true);
        }
    }

    @FXML
    protected void cargarReportes() {
        List<Reporte> recientes = contexto.getReporteService().recientesDeLocalEnNoche(local.getId())
                .stream()
                .filter(r -> r.getEstado() != EstadoReporte.DESCARTADO)
                .toList();
        listaReportes.getItems().setAll(recientes);
        if (recientes.isEmpty()) {
            mostrarMensaje("No hay reportes recientes activos para este local.", false);
        }
    }

    @FXML
    private void alCerrar() {
        ventanaDialogo.close();
    }

    private void mostrarMensaje(String texto, boolean esError) {
        lblMensaje.getStyleClass().setAll(esError ? "error-label" : "exito-label");
        lblMensaje.setText(texto);
        lblMensaje.setVisible(true);
        lblMensaje.setManaged(true);
    }

    private void limpiarMensaje() {
        lblMensaje.setVisible(false);
        lblMensaje.setManaged(false);
    }
}
