package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.google.gson.Gson;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import netscape.javascript.JSObject;

import java.io.IOException;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Controlador de la pantalla principal P-02 (mapa Leaflet de Sevilla).
 */
public class MapaController implements Navegador.ControladorVista {

    @FXML private BorderPane contenedorPrincipal;
    @FXML private Label lblUsuario;
    @FXML private Button btnFijarUbicacion;
    @FXML private Button btnVolverPanel;
    @FXML private Button btnSesion;
    @FXML private WebView webViewMapa;

    private final Gson gson = new Gson();
    private AppContext contexto;
    private Navegador navegador;
    private WebEngine motorWeb;
    // Referencia fuerte al puente para que el recolector de basura no lo elimine
    private PuenteJs puenteJs;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;

        configurarBarraSuperior();
        inicializarMapa();
    }

    private void configurarBarraSuperior() {
        Usuario u = contexto.getSesionActual().getUsuario();
        if (u == null) {
            lblUsuario.setText("Modo invitado");
            btnSesion.setText("Iniciar sesión");
            return;
        }
        lblUsuario.setText(u.getAlias() + " · Reputación " + u.getReputacion().valor());
        btnSesion.setText("Cerrar sesión");
        if (u.getRol() == Rol.PROMOTOR || u.getRol() == Rol.ADMIN) {
            btnVolverPanel.setVisible(true);
            btnVolverPanel.setManaged(true);
        }
    }

    private void inicializarMapa() {
        motorWeb = webViewMapa.getEngine();
        puenteJs = new PuenteJs();
        motorWeb.getLoadWorker().stateProperty().addListener((obs, anterior, estado) -> {
            if (estado == Worker.State.SUCCEEDED) {
                JSObject ventanaJs = (JSObject) motorWeb.executeScript("window");
                ventanaJs.setMember("java", puenteJs);
                pintarLocales(contexto.getLocalService().listarActivos());
            }
        });
        String urlMapa = Objects.requireNonNull(
                getClass().getResource("/mapa/mapa.html"),
                "No se encuentra /mapa/mapa.html").toExternalForm();
        motorWeb.load(urlMapa);
    }

    protected void abrirFichaLocal(long localId) {
        Optional<Local> localOpt = contexto.getLocalService().buscarPorId(localId);
        // CL-13: si el local fue desactivado, se informa y se refresca el mapa
        if (localOpt.isEmpty() || !localOpt.get().isActivo()) {
            contenedorPrincipal.setRight(null);
            Alert alerta = new Alert(Alert.AlertType.INFORMATION, "Este local ya no está disponible.");
            alerta.setHeaderText(null);
            alerta.showAndWait();
            pintarLocales(contexto.getLocalService().listarActivos());
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    getClass().getResource("/fxml/ficha.fxml"), "No se encuentra /fxml/ficha.fxml"));
            Node panel = loader.load();
            FichaLocalController fichaCtrl = loader.getController();
            fichaCtrl.cargar(contexto, navegador, localOpt.get(), () -> contenedorPrincipal.setRight(null));
            contenedorPrincipal.setRight(panel);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir la ficha del local", e);
        }
    }

    public class PuenteJs {
        public void abrirFicha(long localId) {
            Platform.runLater(() -> abrirFichaLocal(localId));
        }
    }

    protected void pintarLocales(List<Local> locales) {
        ZonedDateTime ahora = ZonedDateTime.now(contexto.getReloj());
        List<MarcadorLocalDto> dtos = new ArrayList<>();
        for (Local local : locales) {
            boolean abierto = contexto.getLocalService().estaAbierto(local, ahora);
            // RNF-09: color, icono y texto en cada marcador
            String texto = abierto ? "Sin datos" : "Cerrado";
            String icono = abierto ? "?" : "✕";
            String color = abierto ? "#64748b" : "#475569";
            dtos.add(new MarcadorLocalDto(
                    local.getId(),
                    local.getNombre(),
                    local.getTipo().getEtiqueta(),
                    abierto,
                    texto,
                    color,
                    icono,
                    !abierto,
                    local.getUbicacion().latitud(),
                    local.getUbicacion().longitud()
            ));
        }
        String json = gson.toJson(dtos);
        motorWeb.executeScript("pintarLocales(" + json + ");");
    }

    @FXML
    private void alVolverPanel() {
        Usuario u = contexto.getSesionActual().getUsuario();
        navegador.irSegunRol(u);
    }

    @FXML
    private void alCerrarSesion() {
        contexto.getAuthService().cerrarSesion();
        navegador.irALogin();
    }

    private record MarcadorLocalDto(
            long id,
            String nombre,
            String tipo,
            boolean abierto,
            String estadoTexto,
            String estadoColor,
            String estadoIcono,
            boolean tachado,
            double latitud,
            double longitud) {
    }
}
