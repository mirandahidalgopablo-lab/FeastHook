package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.EventoNoche;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Controlador del panel del promotor P-08: horarios, tramos de precio y eventos.
 */
public class PromotorController implements Navegador.ControladorVista {

    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private Label lblUsuario;
    @FXML private ComboBox<Local> comboLocal;
    @FXML private Label lblMensaje;

    @FXML private ListView<Horario> listaHorarios;
    @FXML private ComboBox<OpcionDia> comboDiaHorario;
    @FXML private TextField campoApertura;
    @FXML private TextField campoCierre;

    @FXML private Label lblCobertura;
    @FXML private ListView<TramoPrecio> listaTramos;
    @FXML private ComboBox<OpcionDia> comboDiaTramo;
    @FXML private TextField campoTramoInicio;
    @FXML private TextField campoTramoFin;
    @FXML private TextField campoTramoPrecio;
    @FXML private Spinner<Integer> spinnerConsumiciones;

    @FXML private ListView<EventoNoche> listaEventos;
    @FXML private DatePicker selectorFechaEvento;
    @FXML private TextField campoTituloEvento;
    @FXML private TextArea campoDescEvento;

    private AppContext contexto;
    private Navegador navegador;

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;

        Usuario u = contexto.getSesionActual().getUsuario();
        if (u != null) {
            lblUsuario.setText(u.getAlias());
        }

        configurarCombosYListas();
        cargarLocalesPromotor();
    }

    private void configurarCombosYListas() {
        comboLocal.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Local item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getNombre());
            }
        });
        comboLocal.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Local item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.getNombre());
            }
        });

        for (DayOfWeek dia : DayOfWeek.values()) {
            OpcionDia op = new OpcionDia(etiquetaDia(dia), dia);
            comboDiaHorario.getItems().add(op);
            comboDiaTramo.getItems().add(op);
        }
        comboDiaHorario.getSelectionModel().select(DayOfWeek.FRIDAY.ordinal());
        comboDiaTramo.getSelectionModel().select(DayOfWeek.FRIDAY.ordinal());

        spinnerConsumiciones.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 5, 1));
        selectorFechaEvento.setValue(LocalDate.now(contexto.getReloj()));

        listaHorarios.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Horario h, boolean empty) {
                super.updateItem(h, empty);
                setText(empty || h == null ? null : String.format("%s · %s – %s",
                        etiquetaDia(h.getDia()), h.getApertura().format(HORA_FMT), h.getCierre().format(HORA_FMT)));
            }
        });

        listaTramos.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(TramoPrecio t, boolean empty) {
                super.updateItem(t, empty);
                setText(empty || t == null ? null : String.format("%s · %s–%s · %.2f € (%d cons.)",
                        etiquetaDia(t.getDia()), t.getInicio().format(HORA_FMT), t.getFin().format(HORA_FMT),
                        t.getPrecioEntrada(), t.getConsumicionesIncluidas()));
            }
        });

        listaEventos.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(EventoNoche e, boolean empty) {
                super.updateItem(e, empty);
                if (empty || e == null) {
                    setText(null);
                } else {
                    String desc = e.getDescripcion() != null ? " — " + e.getDescripcion() : "";
                    setText(e.getNocheOperativa() + " · " + e.getTitulo() + desc);
                }
            }
        });
    }

    private void cargarLocalesPromotor() {
        Usuario u = contexto.getSesionActual().getUsuario();
        if (u == null) {
            return;
        }
        List<Local> locales = contexto.getPromotorService().localesDePromotor(u.getId());
        comboLocal.getItems().setAll(locales);
        if (!locales.isEmpty()) {
            comboLocal.getSelectionModel().selectFirst();
            alCambiarLocal();
        } else {
            mostrarMensaje("Todavía no tienes locales asignados. Pide al administrador que te asigne uno.", true);
        }
    }

    @FXML
    private void alCambiarLocal() {
        Local local = comboLocal.getValue();
        if (local == null) {
            return;
        }
        listaHorarios.getItems().setAll(contexto.getPromotorService().horariosDeLocal(local.getId()));
        listaTramos.getItems().setAll(contexto.getTramoPrecioService().listarPorLocal(local.getId()));
        listaEventos.getItems().setAll(contexto.getPromotorService().eventosDeLocal(local.getId()));
        actualizarAvisoCobertura();
    }

    @FXML
    private void actualizarAvisoCobertura() {
        Local local = comboLocal.getValue();
        OpcionDia op = comboDiaTramo.getValue();
        if (local == null || op == null) {
            lblCobertura.setText("");
            return;
        }
        List<String> huecos = contexto.getTramoPrecioService().detectarHuecos(local.getId(), op.dia());
        if (huecos.isEmpty()) {
            lblCobertura.getStyleClass().setAll("exito-label");
            lblCobertura.setText("Cobertura de " + op.etiqueta() + ": completa (o sin horario definido).");
        } else {
            lblCobertura.getStyleClass().setAll("aviso-label");
            lblCobertura.setText("Huecos sin cubrir en " + op.etiqueta() + ": " + String.join(", ", huecos));
        }
    }

    @FXML
    private void alGuardarHorario() {
        limpiarMensaje();
        Local local = comboLocal.getValue();
        if (local == null) return;
        try {
            OpcionDia op = comboDiaHorario.getValue();
            LocalTime apertura = parsearHora(campoApertura.getText(), "apertura");
            LocalTime cierre = parsearHora(campoCierre.getText(), "cierre");
            contexto.getPromotorService().guardarHorario(
                    contexto.getSesionActual().getUsuario(), local.getId(), op.dia(), apertura, cierre);
            mostrarMensaje("Horario guardado para " + op.etiqueta() + ".", false);
            alCambiarLocal();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alEliminarHorario() {
        limpiarMensaje();
        Local local = comboLocal.getValue();
        Horario sel = listaHorarios.getSelectionModel().getSelectedItem();
        if (local == null || sel == null) return;
        try {
            contexto.getPromotorService().eliminarHorario(
                    contexto.getSesionActual().getUsuario(), local.getId(), sel.getDia());
            mostrarMensaje("Horario eliminado.", false);
            alCambiarLocal();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alGuardarTramo() {
        limpiarMensaje();
        Local local = comboLocal.getValue();
        if (local == null) return;
        try {
            OpcionDia op = comboDiaTramo.getValue();
            LocalTime ini = parsearHora(campoTramoInicio.getText(), "inicio");
            LocalTime fin = parsearHora(campoTramoFin.getText(), "fin");
            BigDecimal precio = parsearPrecio(campoTramoPrecio.getText());
            int cons = spinnerConsumiciones.getValue() != null ? spinnerConsumiciones.getValue() : 0;

            TramoPrecio nuevo = new TramoPrecio(null, local.getId(), op.dia(), ini, fin, precio, cons);
            contexto.getTramoPrecioService().guardar(contexto.getSesionActual().getUsuario(), nuevo);
            mostrarMensaje("Tramo de precio guardado.", false);
            alCambiarLocal();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alEliminarTramo() {
        limpiarMensaje();
        Local local = comboLocal.getValue();
        TramoPrecio sel = listaTramos.getSelectionModel().getSelectedItem();
        if (local == null || sel == null) return;
        try {
            contexto.getTramoPrecioService().eliminar(
                    contexto.getSesionActual().getUsuario(), local.getId(), sel.getId());
            mostrarMensaje("Tramo eliminado.", false);
            alCambiarLocal();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alPublicarEvento() {
        limpiarMensaje();
        Local local = comboLocal.getValue();
        if (local == null) return;
        try {
            contexto.getPromotorService().publicarEvento(
                    contexto.getSesionActual().getUsuario(),
                    local.getId(),
                    selectorFechaEvento.getValue(),
                    campoTituloEvento.getText(),
                    campoDescEvento.getText());
            campoTituloEvento.clear();
            campoDescEvento.clear();
            mostrarMensaje("Evento publicado.", false);
            alCambiarLocal();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
        }
    }

    @FXML
    private void alEliminarEvento() {
        limpiarMensaje();
        Local local = comboLocal.getValue();
        EventoNoche sel = listaEventos.getSelectionModel().getSelectedItem();
        if (local == null || sel == null) return;
        try {
            contexto.getPromotorService().eliminarEvento(
                    contexto.getSesionActual().getUsuario(), local.getId(), sel.getId());
            mostrarMensaje("Evento eliminado.", false);
            alCambiarLocal();
        } catch (ReglaNegocioException | PersistenciaException e) {
            mostrarMensaje(e.getMessage(), true);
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

    private LocalTime parsearHora(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new DatoInvalidoException("Introduce la hora de " + campo + " en formato HH:mm");
        }
        try {
            return LocalTime.parse(texto.trim(), HORA_FMT);
        } catch (DateTimeParseException e) {
            throw new DatoInvalidoException("Formato inválido en hora de " + campo + " (usa HH:mm, ej: 23:30)");
        }
    }

    private BigDecimal parsearPrecio(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new DatoInvalidoException("Introduce el precio de entrada");
        }
        try {
            return new BigDecimal(texto.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new DatoInvalidoException("Precio inválido (ej: 10,00)");
        }
    }

    private String etiquetaDia(DayOfWeek dia) {
        return switch (dia) {
            case MONDAY -> "Lunes";
            case TUESDAY -> "Martes";
            case WEDNESDAY -> "Miércoles";
            case THURSDAY -> "Jueves";
            case FRIDAY -> "Viernes";
            case SATURDAY -> "Sábado";
            case SUNDAY -> "Domingo";
        };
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

    private record OpcionDia(String etiqueta, DayOfWeek dia) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }
}
