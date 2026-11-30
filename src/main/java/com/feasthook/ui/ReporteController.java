package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.PersistenciaException;
import com.feasthook.excepcion.ReglaNegocioException;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.servicio.DatosReporte;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.stage.Stage;

import java.math.BigDecimal;

/**
 * Controlador del diálogo P-04 para enviar un reporte rápido en 3 interacciones (RNF-08).
 */
public class ReporteController {

    @FXML private Label lblTitulo;
    @FXML private ToggleButton btnAforo1;
    @FXML private ToggleButton btnAforo2;
    @FXML private ToggleButton btnAforo3;
    @FXML private ToggleButton btnAforo4;
    @FXML private ToggleButton btnAforo5;
    @FXML private ComboBox<OpcionCola> comboCola;
    @FXML private TextField campoEntrada;
    @FXML private TextField campoCopa;
    @FXML private Label lblResultado;
    @FXML private Button btnCancelar;
    @FXML private Button btnEnviar;

    private final ToggleGroup grupoAforo = new ToggleGroup();
    private AppContext contexto;
    private Local local;
    private Stage ventanaDialogo;
    private Runnable alCompletar;

    public void configurar(AppContext contexto, Local local, Stage ventanaDialogo, Runnable alCompletar) {
        this.contexto = contexto;
        this.local = local;
        this.ventanaDialogo = ventanaDialogo;
        this.alCompletar = alCompletar;

        lblTitulo.setText("Reportar · " + local.getNombre());

        configurarBotonesAforo();
        configurarSelectorCola();

        campoEntrada.textProperty().addListener((obs, a, b) -> actualizarEstadoBotonEnviar());
        campoCopa.textProperty().addListener((obs, a, b) -> actualizarEstadoBotonEnviar());
    }

    private void configurarBotonesAforo() {
        ToggleButton[] botones = {btnAforo1, btnAforo2, btnAforo3, btnAforo4, btnAforo5};
        for (int i = 0; i < botones.length; i++) {
            botones[i].setToggleGroup(grupoAforo);
            botones[i].setUserData(i + 1);
        }
    }

    private void configurarSelectorCola() {
        comboCola.getItems().add(new OpcionCola("Sin especificar", null));
        for (int min = 0; min <= 120; min += 5) {
            comboCola.getItems().add(new OpcionCola(min + " min", min));
        }
        comboCola.getSelectionModel().selectFirst();
    }

    @FXML
    private void actualizarEstadoBotonEnviar() {
        boolean hayAforo = grupoAforo.getSelectedToggle() != null;
        OpcionCola cola = comboCola.getValue();
        boolean hayCola = cola != null && cola.minutos() != null;
        boolean hayEntrada = campoEntrada.getText() != null && !campoEntrada.getText().isBlank();
        boolean hayCopa = campoCopa.getText() != null && !campoCopa.getText().isBlank();
        // CL-01: el botón de enviar permanece desactivado hasta rellenar al menos un dato
        btnEnviar.setDisable(!(hayAforo || hayCola || hayEntrada || hayCopa));
    }

    @FXML
    private void alEnviar() {
        btnEnviar.setDisable(true);
        try {
            Integer aforo = grupoAforo.getSelectedToggle() != null
                    ? (Integer) grupoAforo.getSelectedToggle().getUserData()
                    : null;
            OpcionCola opcionCola = comboCola.getValue();
            Integer cola = opcionCola != null ? opcionCola.minutos() : null;
            BigDecimal entrada = parsearPrecio(campoEntrada.getText(), "precio de entrada");
            BigDecimal copa = parsearPrecio(campoCopa.getText(), "precio de copa");

            DatosReporte datos = new DatosReporte(aforo, cola, entrada, copa);
            Reporte guardado = contexto.getReporteService().emitir(
                    contexto.getSesionActual().getUsuario(),
                    local.getId(),
                    contexto.getSesionActual().getUbicacionSimulada(),
                    contexto.getSesionActual().getPrecisionMetros(),
                    datos
            );

            if (guardado.getEstado() == EstadoReporte.VALIDO) {
                mostrarMensaje("Reporte válido: ya cuenta para el estado del local.", false);
            } else {
                mostrarMensaje("Pendiente de confirmación: necesita que otros usuarios lo confirmen.", false);
            }
            if (alCompletar != null) {
                alCompletar.run();
            }
        } catch (ReglaNegocioException e) {
            mostrarMensaje(e.getMessage(), true);
            actualizarEstadoBotonEnviar();
        } catch (PersistenciaException e) {
            mostrarMensaje("Error al guardar el reporte en la base de datos.", true);
            actualizarEstadoBotonEnviar();
        }
    }

    // CL-03: acepta coma o punto ("10,5" y "10.5") y rechaza texto no numérico
    private BigDecimal parsearPrecio(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String normalizado = texto.trim().replace(',', '.');
        try {
            return new BigDecimal(normalizado);
        } catch (NumberFormatException e) {
            throw new DatoInvalidoException("El " + campo + " debe ser un número válido (ej: 10,50)");
        }
    }

    @FXML
    private void alCancelar() {
        ventanaDialogo.close();
    }

    private void mostrarMensaje(String texto, boolean esError) {
        lblResultado.getStyleClass().setAll(esError ? "error-label" : "exito-label");
        lblResultado.setText(texto);
        lblResultado.setVisible(true);
        lblResultado.setManaged(true);
    }

    private record OpcionCola(String etiqueta, Integer minutos) {
        @Override
        public String toString() {
            return etiqueta;
        }
    }
}
