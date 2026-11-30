package com.feasthook.ui;

import com.feasthook.app.AppContext;
import com.feasthook.modelo.Alerta;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Notificacion;
import com.feasthook.modelo.TipoAlerta;
import com.feasthook.modelo.Usuario;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Controlador de la pantalla P-07: campana de alertas de locales favoritos (RF-22).
 */
public class AlertasController {

    private static final DateTimeFormatter FECHA_FMT = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    @FXML private ListView<Notificacion> listaAlertas;
    @FXML private Label lblEstado;

    private AppContext contexto;
    private Stage ventanaDialogo;
    private Consumer<Long> alIrALocal;
    private Runnable alActualizarContador;

    public void configurar(AppContext contexto, Stage ventanaDialogo,
                           Consumer<Long> alIrALocal, Runnable alActualizarContador) {
        this.contexto = contexto;
        this.ventanaDialogo = ventanaDialogo;
        this.alIrALocal = alIrALocal;
        this.alActualizarContador = alActualizarContador;

        listaAlertas.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(Notificacion n, boolean empty) {
                super.updateItem(n, empty);
                if (empty || n == null) {
                    setGraphic(null);
                    return;
                }
                setGraphic(crearFila(n));
            }
        });

        cargarNotificaciones();
    }

    private HBox crearFila(Notificacion n) {
        Optional<Alerta> alertaOpt = contexto.getAlertaService().buscarAlerta(n.getAlertaId());
        String titulo = "Alerta #" + n.getAlertaId();
        String detalle = "";
        Long localId = null;

        if (alertaOpt.isPresent()) {
            Alerta a = alertaOpt.get();
            localId = a.getLocalId();
            String nombreLocal = contexto.getLocalService().buscarPorId(a.getLocalId())
                    .map(Local::getNombre)
                    .orElse("Local #" + a.getLocalId());

            String tipoTexto = a.getTipo() == TipoAlerta.DISCREPANCIA_PRECIO
                    ? "Precio distinto al publicado en " + nombreLocal
                    : "Local vacío en " + nombreLocal;
            titulo = (n.isLeida() ? "" : "● [Nueva] ") + tipoTexto;
            String estadoAlerta = a.estaActiva() ? "Activa" : "Cerrada";
            String valor = a.getValorDetectado() != null ? a.getValorDetectado() + " · " : "";
            detalle = valor + estadoAlerta + " · " + FECHA_FMT.format(n.getFecha().atZone(ZoneId.systemDefault()));
        }

        Label lblTit = new Label(titulo);
        lblTit.getStyleClass().add(n.isLeida() ? "subtitulo" : "etiqueta-campo");
        lblTit.setWrapText(true);

        Label lblDet = new Label(detalle);
        lblDet.getStyleClass().add("subtitulo");
        lblDet.setWrapText(true);

        VBox info = new VBox(3, lblTit, lblDet);
        HBox.setHgrow(info, Priority.ALWAYS);

        Button btnLeida = new Button("Leída");
        btnLeida.getStyleClass().add("boton-secundario");
        btnLeida.setDisable(n.isLeida());
        btnLeida.setOnAction(e -> {
            contexto.getAlertaService().marcarLeida(n.getId());
            cargarNotificaciones();
            if (alActualizarContador != null) {
                alActualizarContador.run();
            }
        });

        Button btnIr = new Button("Ir al local");
        btnIr.getStyleClass().add("boton-primario");
        Long idDestino = localId;
        btnIr.setDisable(idDestino == null);
        btnIr.setOnAction(e -> {
            if (!n.isLeida()) {
                contexto.getAlertaService().marcarLeida(n.getId());
                if (alActualizarContador != null) {
                    alActualizarContador.run();
                }
            }
            ventanaDialogo.close();
            if (idDestino != null && alIrALocal != null) {
                alIrALocal.accept(idDestino);
            }
        });

        HBox fila = new HBox(8, info, btnLeida, btnIr);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    private void cargarNotificaciones() {
        Usuario u = contexto.getSesionActual().getUsuario();
        if (u == null) {
            return;
        }
        List<Notificacion> lista = contexto.getAlertaService().listarNotificaciones(u.getId());
        listaAlertas.getItems().setAll(lista);
        boolean vacia = lista.isEmpty();
        lblEstado.setText("No tienes notificaciones todavía. Marca locales como favoritos para recibir alertas.");
        lblEstado.setVisible(vacia);
        lblEstado.setManaged(vacia);
    }

    @FXML
    private void alCerrar() {
        ventanaDialogo.close();
    }
}
