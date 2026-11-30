package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Controlador del panel de administración P-09: locales, reportes sospechosos y usuarios.
 */
public class AdminController implements Navegador.ControladorVista {

    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    @FXML private Label lblAdmin;
    @FXML private Label lblMensaje;

    @FXML private ListView<Local> listaLocales;
    @FXML private TextField campoLocalNombre;
    @FXML private ComboBox<TipoLocal> comboLocalTipo;
    @FXML private TextField campoLocalLat;
    @FXML private TextField campoLocalLon;
    @FXML private TextField campoLocalDireccion;
    @FXML private TextField campoLocalAforo;
    @FXML private ComboBox<OpcionPromotor> comboLocalPromotor;
    @FXML private CheckBox chkLocalActivo;

    @FXML private ListView<Reporte> listaSospechosos;
    @FXML private ListView<Usuario> listaUsuarios;
    @FXML private TextField campoMotivoSuspension;

    private AppContext contexto;
    private Navegador navegador;
    private Local localEnEdicion;
    private final Map<Long, String> nombresLocal = new HashMap<>();

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;

        Usuario u = contexto.getSesionActual().getUsuario();
        if (u != null) {
            lblAdmin.setText(u.getAlias());
        }

        configurarControles();
        cargarDatos();
    }

    private void configurarControles() {
        comboLocalTipo.getItems().setAll(TipoLocal.values());
        comboLocalTipo.getSelectionModel().selectFirst();

        listaLocales.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Local l, boolean empty) {
                super.updateItem(l, empty);
                if (empty || l == null) {
                    setText(null);
                } else {
                    String estado = l.isActivo() ? "Activo" : "Inactivo";
                    setText(l.getNombre() + " · " + l.getTipo().getEtiqueta() + " · " + estado);
                }
            }
        });
        listaLocales.getSelectionModel().selectedItemProperty().addListener((obs, a, sel) -> {
            if (sel != null) {
                cargarLocalEnFormulario(sel);
            }
        });

        listaSospechosos.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Reporte r, boolean empty) {
                super.updateItem(r, empty);
                if (empty || r == null) {
                    setText(null);
                } else {
                    String nombre = nombresLocal.getOrDefault(r.getLocalId(), "Local #" + r.getLocalId());
                    String fecha = FECHA_FMT.format(r.getInstante().atZone(contexto.getReloj().getZone()));
                    setText(String.format("#%d · %s · %s · Usuario #%d · aforo=%s cola=%s entrada=%s",
                            r.getId(), nombre, fecha, r.getUsuarioId(),
                            r.getNivelAforo(), r.getColaMin(), r.getPrecioEntrada()));
                }
            }
        });

        listaUsuarios.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Usuario u, boolean empty) {
                super.updateItem(u, empty);
                if (empty || u == null) {
                    setText(null);
                } else {
                    String motivo = u.getMotivoSuspension() != null ? " (" + u.getMotivoSuspension() + ")" : "";
                    setText(String.format("%s <%s> · %s · Rep: %s · %s%s",
                            u.getAlias(), u.getEmail(), u.getRol(), u.getReputacion().valor(),
                            u.getEstado(), motivo));
                }
            }
        });
    }

    @FXML
    protected void cargarDatos() {
        nombresLocal.clear();
        var locales = contexto.getAdminService().listarTodosLocales();
        for (Local l : locales) {
            nombresLocal.put(l.getId(), l.getNombre());
        }
        listaLocales.getItems().setAll(locales);

        comboLocalPromotor.getItems().clear();
        comboLocalPromotor.getItems().add(new OpcionPromotor("Sin promotor asignado", null));
        for (Usuario p : contexto.getAdminService().listarPromotores()) {
            comboLocalPromotor.getItems().add(new OpcionPromotor(p.getAlias() + " (" + p.getEmail() + ")", p.getId()));
        }
        comboLocalPromotor.getSelectionModel().selectFirst();

        listaSospechosos.getItems().setAll(contexto.getAdminService().listarReportesSospechosos());
        listaUsuarios.getItems().setAll(contexto.getAdminService().listarUsuarios());
    }

    private void cargarLocalEnFormulario(Local l) {
        localEnEdicion = l;
        campoLocalNombre.setText(l.getNombre());
        comboLocalTipo.setValue(l.getTipo());
        campoLocalLat.setText(String.valueOf(l.getUbicacion().latitud()));
        campoLocalLon.setText(String.valueOf(l.getUbicacion().longitud()));
        campoLocalDireccion.setText(l.getDireccion());
        campoLocalAforo.setText(String.valueOf(l.getAforoLegal()));
        chkLocalActivo.setSelected(l.isActivo());

        comboLocalPromotor.getSelectionModel().selectFirst();
        if (l.getPromotorId() != null) {
            for (OpcionPromotor op : comboLocalPromotor.getItems()) {
                if (l.getPromotorId().equals(op.id())) {
                    comboLocalPromotor.setValue(op);
                    break;
                }
            }
        }
    }

    @FXML
    private void alNuevoLocal() {
        localEnEdicion = null;
        listaLocales.getSelectionModel().clearSelection();
        campoLocalNombre.clear();
        campoLocalLat.clear();
        campoLocalLon.clear();
        campoLocalDireccion.clear();
        campoLocalAforo.clear();
        chkLocalActivo.setSelected(true);
        comboLocalPromotor.getSelectionModel().selectFirst();
    }

    @FXML
    private void alGuardarLocal() {
        limpiarMensaje();
        try {
            double lat = parsearDouble(campoLocalLat.getText(), "latitud");
            double lon = parsearDouble(campoLocalLon.getText(), "longitud");
            int aforo = parsearInt(campoLocalAforo.getText(), "aforo legal");
            Coordenada coord = new Coordenada(lat, lon);

            // CL-04: si cae fuera del área aproximada de Sevilla, pedir confirmación
            if (lat < 37.30 || lat > 37.46 || lon < -6.08 || lon > -5.88) {
                Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                        "Las coordenadas quedan fuera de Sevilla. ¿Guardar igualmente?");
                confirm.setHeaderText(null);
                Optional<ButtonType> resp = confirm.showAndWait();
                if (resp.isEmpty() || resp.get() != ButtonType.OK) {
                    return;
                }
            }

            OpcionPromotor prom = comboLocalPromotor.getValue();
            Long promotorId = prom != null ? prom.id() : null;

            Local local = localEnEdicion != null ? localEnEdicion : new Local();
            local.setNombre(campoLocalNombre.getText().trim());
            local.setTipo(comboLocalTipo.getValue());
            local.setUbicacion(coord);
            local.setDireccion(campoLocalDireccion.getText().trim());
            local.setAforoLegal(aforo);
            local.setActivo(chkLocalActivo.isSelected());
            local.setPromotorId(promotorId);

            contexto.getAdminService().guardarLocal(contexto.getSesionActual().getUsuario(), local);
            mostrarMensaje("Local guardado correctamente.", false);
            alNuevoLocal();
            cargarDatos();
        } catch (IllegalArgumentException e) {
            mostrarMensaje(e.getMessage(), true);
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alDescartarReporte() {
        limpiarMensaje();
        Reporte sel = listaSospechosos.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        try {
            contexto.getAdminService().descartarReporteSospechoso(
                    contexto.getSesionActual().getUsuario(), sel.getId());
            mostrarMensaje("Reporte #" + sel.getId() + " descartado y reputación actualizada.", false);
            cargarDatos();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alSuspenderUsuario() {
        limpiarMensaje();
        Usuario sel = listaUsuarios.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        try {
            contexto.getAdminService().suspenderUsuario(
                    contexto.getSesionActual().getUsuario(), sel.getId(), campoMotivoSuspension.getText());
            campoMotivoSuspension.clear();
            mostrarMensaje("Usuario '" + sel.getAlias() + "' suspendido.", false);
            cargarDatos();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alReactivarUsuario() {
        limpiarMensaje();
        Usuario sel = listaUsuarios.getSelectionModel().getSelectedItem();
        if (sel == null) {
            return;
        }
        try {
            contexto.getAdminService().reactivarUsuario(
                    contexto.getSesionActual().getUsuario(), sel.getId());
            mostrarMensaje("Usuario '" + sel.getAlias() + "' reactivado.", false);
            cargarDatos();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alAbrirSimulador() {
        mostrarMensaje("El simulador de noche se implementa en la Fase 6.", false);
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

    private double parsearDouble(String txt, String campo) {
        try {
            return Double.parseDouble(txt.trim().replace(',', '.'));
        } catch (Exception e) {
            throw new DatoInvalidoException("Valor numérico inválido en " + campo);
        }
    }

    private int parsearInt(String txt, String campo) {
        try {
            return Integer.parseInt(txt.trim());
        } catch (Exception e) {
            throw new DatoInvalidoException("Número entero inválido en " + campo);
        }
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

    private record OpcionPromotor(String etiqueta, Long id) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }
}
