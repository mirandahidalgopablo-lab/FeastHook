package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.IntervaloMinimoException;
import com.feasthook.excepcion.LocalCerradoException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.UsuarioRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.util.EstadoLocalCambiado;
import com.feasthook.util.EventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReporteServiceMockitoTest {

    @Mock private ReporteRepository reporteRepository;
    @Mock private LocalRepository localRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private HorarioService horarioService;
    @Mock private ReputacionService reputacionService;
    @Mock private AlertaService alertaService;
    @Mock private TransactionManager transactionManager;
    @Mock private EventBus eventBus;

    private ReporteService reporteService;
    private Instant ahora;
    private Local local;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        Configuracion config = new Configuracion();
        ahora = Instant.parse("2026-11-28T00:30:00Z");
        Clock relojFijo = Clock.fixed(ahora, ZoneId.of("Europe/Madrid"));
        GeocercaService geocercaService = new GeocercaService(config);
        ConsensoService consensoService = new ConsensoService(ParametrosConsenso.desde(config));

        reporteService = new ReporteService(
                reporteRepository, localRepository, usuarioRepository,
                geocercaService, horarioService, consensoService, reputacionService, alertaService,
                transactionManager, eventBus, config, relojFijo
        );

        local = new Local(1L, "Sala Hércules", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda, 42", 450, true, 2L);
        usuario = new Usuario(3L, "pablo", "pablo@feasthook.es", "hash", Rol.USUARIO,
                Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, ahora);

        lenient().when(transactionManager.enTransaccion(any(Supplier.class)))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
    }

    @Test
    void emiteReporteValidoEvaluaAlertasYPublicaEvento() {
        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(horarioService.estaAbierto(eq(local), any())).thenReturn(true);
        when(horarioService.nocheOperativa(ahora)).thenReturn(LocalDate.of(2026, 11, 27));
        when(reporteRepository.ultimoDeUsuarioEnLocal(3L, 1L)).thenReturn(Optional.empty());
        when(reporteRepository.ultimoDeUsuario(3L)).thenReturn(Optional.empty());
        when(reporteRepository.recientesDeLocalEnNoche(eq(1L), any(), any())).thenReturn(List.of());
        when(reporteRepository.guardar(any(Reporte.class))).thenAnswer(inv -> {
            Reporte r = inv.getArgument(0);
            r.setId(99L);
            return r;
        });

        DatosReporte datos = new DatosReporte(4, 15, new BigDecimal("12.00"), new BigDecimal("8.00"));
        Reporte resultado = reporteService.emitir(usuario, 1L, local.getUbicacion(), 15.0, datos);

        ArgumentCaptor<EstadoLocalCambiado> captorEvento = ArgumentCaptor.forClass(EstadoLocalCambiado.class);
        verify(alertaService).evaluar(eq(local), any(), any());
        verify(eventBus).publicar(captorEvento.capture());

        assertAll(
                () -> assertEquals(99L, resultado.getId()),
                () -> assertEquals(EstadoReporte.VALIDO, resultado.getEstado()),
                () -> assertEquals(0.0, resultado.getDistanciaM(), 0.001),
                () -> assertEquals(1L, captorEvento.getValue().localId())
        );
    }

    @Test
    void rechazaDatosInvalidosSinConsultarRepositorios() {
        assertAll(
                () -> assertThrows(DatoInvalidoException.class,
                        () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, null)),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, new DatosReporte(null, null, null, null))),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, new DatosReporte(6, null, null, null))),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, new DatosReporte(null, 241, null, null))),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, new DatosReporte(null, null, new BigDecimal("100.01"), null))),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, new DatosReporte(null, null, null, new BigDecimal("-1.00"))))
        );
        verifyNoInteractions(localRepository, reporteRepository, alertaService, eventBus);
    }

    @Test
    void rechazaLocalCerradoEIntervaloInferiorAQuinceMinutos() {
        DatosReporte datos = new DatosReporte(3, 10, null, null);
        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(horarioService.estaAbierto(eq(local), any())).thenReturn(false);

        assertThrows(LocalCerradoException.class,
                () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, datos));

        when(horarioService.estaAbierto(eq(local), any())).thenReturn(true);
        Reporte reciente = new Reporte(10L, 3L, 1L, ahora.minus(14, ChronoUnit.MINUTES),
                LocalDate.of(2026, 11, 27), 3, 10, null, null, 10.0, EstadoReporte.VALIDO, null, null);
        when(reporteRepository.ultimoDeUsuarioEnLocal(3L, 1L)).thenReturn(Optional.of(reciente));

        assertThrows(IntervaloMinimoException.class,
                () -> reporteService.emitir(usuario, 1L, local.getUbicacion(), 10.0, datos));
        verify(reporteRepository, never()).guardar(any());
    }

    @Test
    void guardaComoSospechosoSiReputacionEsBajaYNoEvaluaAlertas() {
        Usuario bajo = new Usuario(8L, "nuevo", "n@feasthook.es", "hash", Rol.USUARIO,
                Reputacion.de(0.40), EstadoCuenta.ACTIVA, null, false, null, ahora);
        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(horarioService.estaAbierto(eq(local), any())).thenReturn(true);
        when(horarioService.nocheOperativa(ahora)).thenReturn(LocalDate.of(2026, 11, 27));
        when(reporteRepository.ultimoDeUsuarioEnLocal(8L, 1L)).thenReturn(Optional.empty());
        when(reporteRepository.ultimoDeUsuario(8L)).thenReturn(Optional.empty());
        when(reporteRepository.recientesDeLocalEnNoche(eq(1L), any(), any())).thenReturn(List.of());
        when(reporteRepository.guardar(any(Reporte.class))).thenAnswer(inv -> inv.getArgument(0));

        Reporte guardado = reporteService.emitir(bajo, 1L, local.getUbicacion(), 10.0, new DatosReporte(2, null, null, null));

        assertEquals(EstadoReporte.SOSPECHOSO, guardado.getEstado());
        verify(alertaService, never()).evaluar(any(), any(), any());
        verify(eventBus, never()).publicar(any());
        verify(usuarioRepository, never()).reputacionesPorIds(any());
    }

    @Test
    void calculaEstadoActualCargandoReputacionesEnLote() {
        Reporte r1 = new Reporte(1L, 10L, 1L, ahora.minus(5, ChronoUnit.MINUTES),
                LocalDate.of(2026, 11, 27), 4, 15, new BigDecimal("12.00"), null, 10.0, EstadoReporte.VALIDO, null, null);
        Reporte r2 = new Reporte(2L, 11L, 1L, ahora.minus(3, ChronoUnit.MINUTES),
                LocalDate.of(2026, 11, 27), 4, 15, new BigDecimal("12.00"), null, 10.0, EstadoReporte.VALIDO, null, null);

        when(horarioService.nocheOperativa(ahora)).thenReturn(LocalDate.of(2026, 11, 27));
        when(reporteRepository.recientesDeLocalEnNoche(eq(1L), any(), any())).thenReturn(List.of(r1, r2));
        when(usuarioRepository.reputacionesPorIds(any())).thenReturn(Map.of(
                10L, Reputacion.inicial(),
                11L, Reputacion.inicial()
        ));

        var estado = reporteService.calcularEstadoActual(1L);
        assertEquals(4, estado.nivelAforo());
        assertEquals(15, estado.colaMin());
        verify(usuarioRepository).reputacionesPorIds(any());
    }
}
