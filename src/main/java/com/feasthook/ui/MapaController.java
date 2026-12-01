package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.NivelAforo;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.Usuario;
import com.feasthook.util.EstadoLocalCambiado;
import com.google.gson.Gson;
import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Modality;
import javafx.stage.Stage;
import netscape.javascript.JSObject;

import java.io.IOException;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Controlador de la pantalla principal P-02 (mapa Leaflet de Sevilla y filtros RF-11).
 */
public class MapaController implements Navegador.ControladorVista {

    @FXML private BorderPane contenedorPrincipal;
    @FXML private Label lblUsuario;
    @FXML private ComboBox<OpcionTipo> comboTipo;
    @FXML private CheckBox chkAbiertoAhora;
    @FXML private Button btnLista;
    @FXML private ToggleButton btnModoPrueba;
    @FXML private Label lblPrecision;
    @FXML private Spinner<Integer> spinnerPrecision;
    @FXML private Button btnFijarUbicacion;
    @FXML private Button btnCampana;
    @FXML private Button btnMiActividad;
    @FXML private Button btnVolverPanel;
    @FXML private Button btnSesion;
    @FXML private VBox panelLista;
    @FXML private ListView<Local> listaLocales;
    @FXML private WebView webViewMapa;

    private final Gson gson = new Gson();
    private AppContext contexto;
    private Navegador navegador;
    private WebEngine motorWeb;
    private boolean mapaListo;
    private boolean seleccionandoUbicacion;
    private Long localAbiertoId;
    private Consumer<EstadoLocalCambiado> oyenteEstado;
    // Referencia fuerte al puente para que el recolector de basura no lo elimine
    private PuenteJs puenteJs;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;

        configurarBarraSuperior();
        configurarFiltrosYLista();
        inicializarMapa();
        suscribirEventos();
    }

    private void suscribirEventos() {
        oyenteEstado = evento -> Platform.runLater(() -> {
            aplicarFiltros();
            actualizarCampana();
            if (localAbiertoId != null && localAbiertoId.equals(evento.localId())) {
                abrirFichaLocal(evento.localId());
            }
        });
        contexto.getEventBus().suscribir(EstadoLocalCambiado.class, oyenteEstado);
    }

    private void configurarBarraSuperior() {
        int precisionInicial = (int) Math.round(contexto.getSesionActual().getPrecisionMetros());
        spinnerPrecision.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(5, 100, precisionInicial, 5));
        spinnerPrecision.setEditable(true);
        spinnerPrecision.valueProperty().addListener((obs, a, nueva) -> {
            Coordenada actual = contexto.getSesionActual().getUbicacionSimulada();
            if (actual != null && nueva != null) {
                contexto.getSesionActual().establecerUbicacion(actual, nueva);
                if (mapaListo) {
                    pintarUbicacionEnMapa(actual, nueva);
                }
            }
        });
        btnModoPrueba.setSelected(contexto.getSesionActual().isModoPrueba());
        if (contexto.getSesionActual().getUbicacionSimulada() != null) {
            btnFijarUbicacion.setText("Ubicación fijada (±" + precisionInicial + " m)");
        }

        Usuario u = contexto.getSesionActual().getUsuario();
        if (u == null) {
            lblUsuario.setText("Modo invitado");
            btnSesion.setText("Iniciar sesión");
            ocultarControlesUbicacion();
            btnCampana.setVisible(false);
            btnCampana.setManaged(false);
            btnMiActividad.setVisible(false);
            btnMiActividad.setManaged(false);
            return;
        }
        u = contexto.getReputacionService().recargarUsuario(u.getId()).orElse(u);
        contexto.getSesionActual().iniciar(u);
        lblUsuario.setText(u.getAlias() + " · Reputación " + u.getReputacion().valor());
        btnSesion.setText("Cerrar sesión");
        if (u.getRol() == Rol.PROMOTOR) {
            ocultarControlesUbicacion();
            btnCampana.setVisible(false);
            btnCampana.setManaged(false);
            btnMiActividad.setVisible(false);
            btnMiActividad.setManaged(false);
        } else {
            actualizarCampana();
        }
        if (u.getRol() == Rol.PROMOTOR || u.getRol() == Rol.ADMIN) {
            btnVolverPanel.setVisible(true);
            btnVolverPanel.setManaged(true);
        }
    }

    private void actualizarCampana() {
        Usuario u = contexto.getSesionActual().getUsuario();
        if (u == null || u.getRol() == Rol.PROMOTOR) {
            return;
        }
        int noLeidas = contexto.getAlertaService().contarNoLeidas(u.getId());
        btnCampana.setText("🔔 " + noLeidas);
        btnCampana.getStyleClass().setAll(noLeidas > 0 ? "boton-primario" : "boton-secundario");
    }

    private void ocultarControlesUbicacion() {
        lblPrecision.setVisible(false);
        lblPrecision.setManaged(false);
        spinnerPrecision.setVisible(false);
        spinnerPrecision.setManaged(false);
        btnFijarUbicacion.setVisible(false);
        btnFijarUbicacion.setManaged(false);
    }

    private void configurarFiltrosYLista() {
        comboTipo.getItems().add(new OpcionTipo("Todos los tipos", null));
        for (TipoLocal tipo : TipoLocal.values()) {
            comboTipo.getItems().add(new OpcionTipo(tipo.getEtiqueta(), tipo));
        }
        comboTipo.getSelectionModel().selectFirst();

        // CL-31: lista alternativa de locales utilizable aunque el mapa no tenga conexión
        listaLocales.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Local item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.getNombre() + " (" + item.getTipo().getEtiqueta() + ")");
                }
            }
        });
        listaLocales.setOnMouseClicked(ev -> {
            Local seleccionado = listaLocales.getSelectionModel().getSelectedItem();
            if (seleccionado != null) {
                abrirFichaLocal(seleccionado.getId());
            }
        });
    }

    private void inicializarMapa() {
        motorWeb = webViewMapa.getEngine();
        puenteJs = new PuenteJs();
        motorWeb.getLoadWorker().stateProperty().addListener((obs, anterior, estado) -> {
            if (estado == Worker.State.SUCCEEDED) {
                JSObject ventanaJs = (JSObject) motorWeb.executeScript("window");
                ventanaJs.setMember("java", puenteJs);
                mapaListo = true;
                aplicarFiltros();
                Coordenada previa = contexto.getSesionActual().getUbicacionSimulada();
                if (previa != null) {
                    pintarUbicacionEnMapa(previa, contexto.getSesionActual().getPrecisionMetros());
                }
            }
        });
        String urlMapa = Objects.requireNonNull(
                getClass().getResource("/mapa/mapa.html"),
                "No se encuentra /mapa/mapa.html").toExternalForm();
        motorWeb.load(urlMapa);
    }

    @FXML
    protected void aplicarFiltros() {
        OpcionTipo opcion = comboTipo.getValue();
        TipoLocal tipo = opcion != null ? opcion.tipo() : null;
        boolean soloAbiertos = chkAbiertoAhora.isSelected();

        ZonedDateTime ahora = contexto.getSimuladorNoche().isEnEjecucion()
                && contexto.getSimuladorNoche().getRelojActivo() != null
                ? contexto.getSimuladorNoche().getRelojActivo().ahoraZoned()
                : ZonedDateTime.now(contexto.getReloj());
        List<Local> filtrados = contexto.getLocalService().filtrar(tipo, soloAbiertos, ahora);
        listaLocales.getItems().setAll(filtrados);

        if (mapaListo) {
            pintarLocales(filtrados, ahora);
        }
    }

    @FXML
    private void alAlternarModoPrueba() {
        boolean activo = btnModoPrueba.isSelected();
        contexto.setModoPrueba(activo);
        if (activo && contexto.getSesionActual().getUbicacionSimulada() == null) {
            double precision = spinnerPrecision.getValue() != null ? spinnerPrecision.getValue() : 15.0;
            Coordenada defecto = new Coordenada(37.3992, -5.9936);
            contexto.getSesionActual().establecerUbicacion(defecto, precision);
            btnFijarUbicacion.setText("Ubicación fijada (±" + (int) precision + " m)");
            if (mapaListo) {
                pintarUbicacionEnMapa(defecto, precision);
            }
        }
        aplicarFiltros();
        if (localAbiertoId != null) {
            abrirFichaLocal(localAbiertoId);
        }
    }

    @FXML
    private void alAlternarLista() {
        boolean mostrar = !panelLista.isVisible();
        panelLista.setVisible(mostrar);
        panelLista.setManaged(mostrar);
    }

    @FXML
    private void alFijarUbicacion() {
        if (!mapaListo) {
            return;
        }
        seleccionandoUbicacion = !seleccionandoUbicacion;
        btnFijarUbicacion.setText(seleccionandoUbicacion ? "Pincha en el mapa..." : "Fijar mi ubicación");
        motorWeb.executeScript("activarModoUbicacion(" + seleccionandoUbicacion + ");");
    }

    // RF-15 / RNF-02: la ubicación simulada se guarda solo en SesionActual, nunca en BD
    protected void guardarUbicacionSimulada(double latitud, double longitud) {
        seleccionandoUbicacion = false;
        double precision = spinnerPrecision.getValue() != null ? spinnerPrecision.getValue() : 20.0;
        Coordenada coord = new Coordenada(latitud, longitud);
        contexto.getSesionActual().establecerUbicacion(coord, precision);
        btnFijarUbicacion.setText("Ubicación fijada (±" + (int) precision + " m)");
        if (mapaListo) {
            pintarUbicacionEnMapa(coord, precision);
        }
    }

    private void pintarUbicacionEnMapa(Coordenada coord, double precision) {
        motorWeb.executeScript(String.format(java.util.Locale.US,
                "pintarUbicacionUsuario(%f, %f, %f);", coord.latitud(), coord.longitud(), precision));
    }

    protected void abrirFichaLocal(long localId) {
        Optional<Local> localOpt = contexto.getLocalService().buscarPorId(localId);
        // CL-13: si el local fue desactivado, se informa y se refresca el mapa
        if (localOpt.isEmpty() || !localOpt.get().isActivo()) {
            contenedorPrincipal.setRight(null);
            Alert alerta = new Alert(Alert.AlertType.INFORMATION, "Este local ya no está disponible.");
            alerta.setHeaderText(null);
            alerta.showAndWait();
            aplicarFiltros();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    getClass().getResource("/fxml/ficha.fxml"), "No se encuentra /fxml/ficha.fxml"));
            Node panel = loader.load();
            FichaLocalController fichaCtrl = loader.getController();
            localAbiertoId = localId;
            fichaCtrl.cargar(contexto, navegador, localOpt.get(), () -> {
                localAbiertoId = null;
                contenedorPrincipal.setRight(null);
            });
            contenedorPrincipal.setRight(panel);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir la ficha del local", e);
        }
    }

    public class PuenteJs {
        public void abrirFicha(long localId) {
            Platform.runLater(() -> abrirFichaLocal(localId));
        }

        public void fijarUbicacion(double latitud, double longitud) {
            Platform.runLater(() -> guardarUbicacionSimulada(latitud, longitud));
        }
    }

    protected void pintarLocales(List<Local> locales, ZonedDateTime ahora) {
        List<MarcadorLocalDto> dtos = new ArrayList<>();
        for (Local local : locales) {
            boolean abierto = contexto.getLocalService().estaAbierto(local, ahora);
            String texto;
            String icono;
            String color;
            if (!abierto) {
                texto = "Cerrado";
                icono = "✕";
                color = "#475569";
            } else {
                EstadoLocal estado = contexto.getSimuladorNoche().isEnEjecucion()
                        ? contexto.getSimuladorNoche().getEstadosEnVivo()
                                .getOrDefault(local.getId(), EstadoLocal.sinDatos(0, 0))
                        : contexto.getReporteService().calcularEstadoActual(local.getId());
                if (!estado.suficiente()) {
                    texto = "Sin datos";
                    icono = "?";
                    color = "#64748b";
                } else if (estado.nivelAforo() == null) {
                    texto = "Con datos";
                    icono = "i";
                    color = "#3b82f6";
                } else {
                    NivelAforo nivel = NivelAforo.desdeNivel(estado.nivelAforo());
                    texto = nivel.textoMarcador();
                    icono = nivel.getIcono();
                    color = nivel.getColorHex();
                }
            }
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
    private void alAbrirAlertas() {
        try {
            FXMLLoader loader = new FXMLLoader(Objects.requireNonNull(
                    getClass().getResource("/fxml/alertas.fxml"), "No se encuentra /fxml/alertas.fxml"));
            Parent raiz = loader.load();

            Stage dialogo = new Stage();
            dialogo.initModality(Modality.APPLICATION_MODAL);
            dialogo.initOwner(btnCampana.getScene().getWindow());
            dialogo.setTitle("Alertas de favoritos");

            AlertasController ctrl = loader.getController();
            ctrl.configurar(contexto, dialogo, this::abrirFichaLocal, this::actualizarCampana);

            Scene escena = new Scene(raiz);
            escena.getStylesheets().add(Objects.requireNonNull(
                    getClass().getResource("/css/oscuro.css")).toExternalForm());
            dialogo.setScene(escena);
            dialogo.showAndWait();
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir la ventana de alertas", e);
        }
    }

    @FXML
    private void alIrAMiActividad() {
        desuscribirEventos();
        navegador.irAMiActividad();
    }

    @FXML
    private void alVolverPanel() {
        desuscribirEventos();
        Usuario u = contexto.getSesionActual().getUsuario();
        navegador.irSegunRol(u);
    }

    @FXML
    private void alCerrarSesion() {
        desuscribirEventos();
        contexto.setModoPrueba(false);
        contexto.getAuthService().cerrarSesion();
        navegador.irALogin();
    }

    private void desuscribirEventos() {
        if (oyenteEstado != null) {
            contexto.getEventBus().desuscribir(EstadoLocalCambiado.class, oyenteEstado);
        }
    }

    private record OpcionTipo(String etiqueta, TipoLocal tipo) {
        @Override
        public String toString() {
            return etiqueta;
        }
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
