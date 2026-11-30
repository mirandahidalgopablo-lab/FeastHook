package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Simulacion;
import com.feasthook.servicio.InformeEvaluacion;
import com.feasthook.servicio.ParametrosSimulacion;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Controlador de la pantalla P-10: simulador de noche reproducible con informe (CU-12, RF-24, RF-25).
 */
public class SimuladorController implements Navegador.ControladorVista {

    private static final DateTimeFormatter HORA_FMT = DateTimeFormatter.ofPattern("HH:mm");

    @FXML private ListView<Local> listaLocales;
    @FXML private DatePicker selectorFecha;
    @FXML private Spinner<Integer> spinnerDuracion;
    @FXML private Spinner<Integer> spinnerUsuarios;
    @FXML private Spinner<Integer> spinnerTrolls;
    @FXML private Spinner<Integer> spinnerGrupos;
    @FXML private Spinner<Integer> spinnerTamGrupo;
    @FXML private ComboBox<Local> comboObjetivo;
    @FXML private TextField campoSemilla;
    @FXML private ComboBox<OpcionVelocidad> comboVelocidad;

    @FXML private Button btnIniciar;
    @FXML private Button btnPausar;
    @FXML private Button btnDetener;
    @FXML private ProgressBar barraProgreso;
    @FXML private Label lblProgreso;
    @FXML private Label lblError;
    @FXML private TextArea areaInforme;
    @FXML private ListView<Simulacion> listaHistorial;

    private AppContext contexto;
    private Navegador navegador;
    private final Map<Long, String> nombresLocal = new HashMap<>();

    @Override
    public void inicializar(AppContext contexto, Navegador navegador) {
        this.contexto = contexto;
        this.navegador = navegador;

        configurarFormulario();
        cargarHistorial();
    }

    private void configurarFormulario() {
        List<Local> activos = contexto.getLocalService().listarActivos();
        for (Local l : activos) {
            nombresLocal.put(l.getId(), l.getNombre());
        }

        listaLocales.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        listaLocales.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Local l, boolean empty) {
                super.updateItem(l, empty);
                setText(empty || l == null ? null : l.getNombre() + " (" + l.getTipo().getEtiqueta() + ")");
            }
        });
        listaLocales.getItems().setAll(activos);
        listaLocales.getSelectionModel().selectAll();

        comboObjetivo.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Local l, boolean empty) {
                super.updateItem(l, empty);
                setText(empty || l == null ? null : l.getNombre());
            }
        });
        comboObjetivo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Local l, boolean empty) {
                super.updateItem(l, empty);
                setText(empty || l == null ? null : l.getNombre());
            }
        });
        comboObjetivo.getItems().setAll(activos);
        if (!activos.isEmpty()) {
            comboObjetivo.getSelectionModel().selectFirst();
        }

        // Por defecto el viernes más reciente para que todos los locales tengan horario abierto
        LocalDate viernes = LocalDate.now(contexto.getReloj())
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY));
        selectorFecha.setValue(viernes);

        spinnerDuracion.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(15, 480, 180, 15));
        spinnerUsuarios.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(3, 500, 40, 5));
        spinnerTrolls.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 100, 20, 5));
        spinnerGrupos.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 10, 1, 1));
        spinnerTamGrupo.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 20, 4, 1));

        comboVelocidad.getItems().addAll(
                new OpcionVelocidad("×1 (tiempo real)", 1),
                new OpcionVelocidad("×10", 10),
                new OpcionVelocidad("×60 (1 min = 1 s)", 60),
                new OpcionVelocidad("×600 (rápida)", 600),
                new OpcionVelocidad("×3000 (demo exprés)", 3000)
        );
        comboVelocidad.getSelectionModel().select(3);

        listaHistorial.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Simulacion s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) {
                    setText(null);
                } else {
                    String err = s.getErrorMedioAforo() != null ? s.getErrorMedioAforo().toString() : "-";
                    String pct = s.getPctFranjasCorrectas() != null ? s.getPctFranjasCorrectas() + " %" : "-";
                    setText(String.format("#%d · Semilla %d · %s · Error medio: %s · Franjas correctas: %s",
                            s.getId(), s.getSemilla(), s.getEstado(), err, pct));
                }
            }
        });
    }

    @FXML
    private void alIniciar() {
        limpiarError();
        try {
            ParametrosSimulacion params = construirParametros();
            params.validar();

            btnIniciar.setDisable(true);
            btnPausar.setDisable(false);
            btnPausar.setText("Pausar");
            btnDetener.setDisable(false);
            barraProgreso.setProgress(0);
            areaInforme.clear();

            Task<InformeEvaluacion> tarea = new Task<>() {
                @Override
                protected InformeEvaluacion call() {
                    return contexto.getSimuladorNoche().ejecutar(
                            params,
                            contexto.getSesionActual().getUsuario(),
                            progreso -> Platform.runLater(() -> {
                                double frac = (double) progreso.minutoActual() / progreso.duracionTotal();
                                barraProgreso.setProgress(frac);
                                lblProgreso.setText(String.format(
                                        "Minuto %d / %d · Hora simulada: %s · Reportes emitidos: %d",
                                        progreso.minutoActual(),
                                        progreso.duracionTotal(),
                                        progreso.horaSimulada().format(HORA_FMT),
                                        progreso.reportesEmitidos()));
                            }));
                }
            };

            tarea.setOnSucceeded(ev -> {
                restaurarBotones();
                mostrarInforme(tarea.getValue());
                cargarHistorial();
            });

            tarea.setOnFailed(ev -> {
                restaurarBotones();
                Throwable ex = tarea.getException();
                mostrarError(ex != null ? ex.getMessage() : "Error durante la simulación");
                cargarHistorial();
            });

            Thread hilo = new Thread(tarea, "feasthook-simulador");
            hilo.setDaemon(true);
            hilo.start();
        } catch (ReglaNegocioException | IllegalArgumentException e) {
            mostrarError(e.getMessage());
        }
    }

    @FXML
    private void alPausar() {
        if (contexto.getSimuladorNoche().isPausado()) {
            contexto.getSimuladorNoche().reanudar();
            btnPausar.setText("Pausar");
        } else {
            contexto.getSimuladorNoche().pausar();
            btnPausar.setText("Reanudar");
        }
    }

    @FXML
    private void alDetener() {
        contexto.getSimuladorNoche().detener();
        btnDetener.setDisable(true);
        btnPausar.setDisable(true);
    }

    @FXML
    private void alAbrirMapaEnDirecto() {
        Stage ventanaMapa = new Stage();
        ventanaMapa.setTitle("FeastHook · Mapa en directo");
        Navegador navMapa = new Navegador(ventanaMapa, contexto);
        navMapa.irAMapa();
        ventanaMapa.show();
    }

    @FXML
    private void alVolverPanel() {
        navegador.irSegunRol(contexto.getSesionActual().getUsuario());
    }

    private ParametrosSimulacion construirParametros() {
        List<Long> ids = new ArrayList<>();
        for (Local l : listaLocales.getSelectionModel().getSelectedItems()) {
            ids.add(l.getId());
        }
        long semilla;
        try {
            semilla = Long.parseLong(campoSemilla.getText().trim());
        } catch (Exception e) {
            throw new DatoInvalidoException("La semilla debe ser un número entero");
        }
        Local objetivo = comboObjetivo.getValue();
        OpcionVelocidad vel = comboVelocidad.getValue();
        return new ParametrosSimulacion(
                ids,
                selectorFecha.getValue(),
                spinnerDuracion.getValue(),
                spinnerUsuarios.getValue(),
                spinnerTrolls.getValue(),
                spinnerGrupos.getValue(),
                spinnerTamGrupo.getValue(),
                objetivo != null ? objetivo.getId() : null,
                semilla,
                vel != null ? vel.multiplicador() : 600
        );
    }

    private void mostrarInforme(InformeEvaluacion inf) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("Simulación #%d (semilla %d) · Estado: %s%n",
                inf.simulacionId(), inf.semilla(), inf.estadoFinal()));
        sb.append(String.format("Franjas evaluadas con datos: %d / %d%n",
                inf.franjasConDatos(), inf.totalFranjas()));
        sb.append(String.format("Error medio de aforo: %.3f niveles%n", inf.errorMedioAforo()));
        sb.append(String.format("Franjas correctas (|error| <= 1): %.2f %% %s%n",
                inf.pctFranjasCorrectas(),
                inf.pctFranjasCorrectas() >= 90.0 ? "[Cumple OE-04 >= 90 %]" : ""));
        sb.append(String.format("Reportes emitidos: %d honestos · %d maliciosos%n%n",
                inf.reportesHonestos(), inf.reportesMaliciosos()));
        sb.append("Error medio por local:\n");
        for (var entry : inf.errorMedioPorLocal().entrySet()) {
            String nombre = nombresLocal.getOrDefault(entry.getKey(), "Local #" + entry.getKey());
            sb.append(String.format("  - %s: %.3f niveles%n", nombre, entry.getValue()));
        }
        areaInforme.setText(sb.toString());
        lblProgreso.setText("Simulación finalizada.");
        barraProgreso.setProgress(1.0);
    }

    private void cargarHistorial() {
        listaHistorial.getItems().setAll(contexto.getSimuladorNoche().listarSimulaciones());
    }

    private void restaurarBotones() {
        btnIniciar.setDisable(false);
        btnPausar.setDisable(true);
        btnPausar.setText("Pausar");
        btnDetener.setDisable(true);
    }

    private void mostrarError(String texto) {
        lblError.getStyleClass().setAll("error-label");
        lblError.setText(texto);
        lblError.setVisible(true);
        lblError.setManaged(true);
    }

    private void limpiarError() {
        lblError.setVisible(false);
        lblError.setManaged(false);
    }

    private record OpcionVelocidad(String etiqueta, int multiplicador) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }
}
