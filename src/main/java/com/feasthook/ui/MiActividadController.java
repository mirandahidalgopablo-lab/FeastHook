package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.CambioReputacion;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controlador de la pantalla P-06: reputación, historial de cambios y mis reportes (RF-19).
 */
public class MiActividadController implements Navegador.ControladorVista {

    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    @FXML private Label lblResumenUsuario;
    @FXML private Label lblReputacionActual;
    @FXML private ListView<String> listaMisReportes;
    @FXML private ListView<String> listaCambios;
    @FXML private ListView<Local> listaFavoritos;

    private AppContext contexto;
    private Navegador navegador;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;
        listaFavoritos.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Local item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getNombre() + " (" + item.getTipo().getEtiqueta() + ")");
            }
        });
        cargarDatos();
    }

    @FXML
    protected void cargarDatos() {
        Usuario sesion = contexto.getSesionActual().getUsuario();
        if (sesion == null) {
            navegador.irALogin();
            return;
        }

        Usuario usuario = contexto.getReputacionService()
                .recargarUsuario(sesion.getId())
                .orElse(sesion);
        contexto.getSesionActual().iniciar(usuario);

        lblResumenUsuario.setText(usuario.getAlias() + " · " + usuario.getEstado());
        lblReputacionActual.setText("Reputación actual: " + usuario.getReputacion().valor() + " (rango 0.10 – 2.00)");

        Map<Long, String> nombresLocal = new HashMap<>();
        for (Local l : contexto.getLocalService().listarActivos()) {
            nombresLocal.put(l.getId(), l.getNombre());
        }

        ZoneId zona = contexto.getReloj().getZone();
        List<Reporte> reportes = contexto.getReporteService().listarDeUsuario(usuario.getId());
        listaMisReportes.getItems().clear();
        for (Reporte r : reportes) {
            String nombre = nombresLocal.getOrDefault(r.getLocalId(), "Local #" + r.getLocalId());
            String fecha = FECHA_FMT.format(r.getInstante().atZone(zona));
            listaMisReportes.getItems().add(String.format("[%s] %s · %s · %s",
                    r.getEstado().name(), nombre, fecha, resumirValores(r)));
        }
        if (reportes.isEmpty()) {
            listaMisReportes.getItems().add("Todavía no has enviado ningún reporte.");
        }

        List<CambioReputacion> cambios = contexto.getReputacionService().historialDe(usuario.getId());
        listaCambios.getItems().clear();
        for (CambioReputacion c : cambios) {
            String fecha = FECHA_FMT.format(c.getInstante().atZone(zona));
            String signo = c.getDelta().signum() >= 0 ? "+" : "";
            listaCambios.getItems().add(String.format("%s · %s%s → %s · %s",
                    fecha, signo, c.getDelta(), c.getValorResultante(), c.getMotivo()));
        }
        if (cambios.isEmpty()) {
            listaCambios.getItems().add("Sin variaciones de reputación registradas todavía.");
        }

        List<Local> favoritos = contexto.getFavoritoService().listarFavoritos(usuario.getId());
        listaFavoritos.getItems().setAll(favoritos);
    }

    @FXML
    private void alQuitarFavorito() {
        Local sel = listaFavoritos.getSelectionModel().getSelectedItem();
        Usuario u = contexto.getSesionActual().getUsuario();
        if (sel != null && u != null) {
            contexto.getFavoritoService().quitar(u, sel.getId());
            cargarDatos();
        }
    }

    private String resumirValores(Reporte r) {
        StringBuilder sb = new StringBuilder();
        if (r.getNivelAforo() != null) sb.append("Aforo ").append(r.getNivelAforo()).append("/5");
        if (r.getColaMin() != null) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append("Cola ").append(r.getColaMin()).append("m");
        }
        if (r.getPrecioEntrada() != null) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(String.format("Entr. %.2f€", r.getPrecioEntrada()));
        }
        if (r.getPrecioCopa() != null) {
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(String.format("Copa %.2f€", r.getPrecioCopa()));
        }
        return sb.toString();
    }

    @FXML
    private void alVolverMapa() {
        navegador.irAMapa();
    }
}
