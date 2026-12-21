package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.LimiteVotosException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.excepcion.VotoDuplicadoException;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.Usuario;
import com.feasthook.modelo.Voto;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.ReporteRepository;
import com.feasthook.persistencia.UsuarioRepository;
import com.feasthook.persistencia.VotoRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import com.feasthook.util.EventBus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VotoServiceMockitoTest {

    @Mock private VotoRepository votoRepository;
    @Mock private ReporteRepository reporteRepository;
    @Mock private LocalRepository localRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private HorarioService horarioService;
    @Mock private ReporteService reporteService;
    @Mock private ReputacionService reputacionService;
    @Mock private TransactionManager transactionManager;
    @Mock private EventBus eventBus;

    private VotoService votoService;
    private Instant ahora;
    private Local local;
    private Usuario votante;

    @BeforeEach
    void preparar() {
        Configuracion config = new Configuracion();
        ahora = Instant.parse("2026-11-28T01:00:00Z");
        Clock reloj = Clock.fixed(ahora, ZoneOffset.UTC);
        votoService = new VotoService(
                votoRepository, reporteRepository, localRepository, usuarioRepository,
                new GeocercaService(config), horarioService, reporteService, reputacionService,
                transactionManager, eventBus, config, reloj
        );

        local = new Local(1L, "Sala Hércules", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda, 42", 450, true, 2L);
        votante = new Usuario(4L, "lucia", "lucia@feasthook.es", "hash", Rol.USUARIO,
                Reputacion.de(1.15), EstadoCuenta.ACTIVA, null, false, null, ahora);

        lenient().when(transactionManager.enTransaccion(any(Supplier.class)))
                .thenAnswer(inv -> ((Supplier<?>) inv.getArgument(0)).get());
    }

    @Test
    void rechazaVotoPropioCaducadoDuplicadoYLimiteDiario() {
        Reporte propio = reporte(10L, 4L, 5, EstadoReporte.VALIDO);
        Reporte caducado = reporte(11L, 3L, 90, EstadoReporte.VALIDO);
        Reporte resuelto = reporte(12L, 3L, 10, EstadoReporte.CONSENSUADO);
        Reporte valido = reporte(13L, 3L, 10, EstadoReporte.VALIDO);

        when(reporteRepository.bloquearParaResolver(10L)).thenReturn(Optional.of(propio));
        when(reporteRepository.bloquearParaResolver(11L)).thenReturn(Optional.of(caducado));
        when(reporteRepository.bloquearParaResolver(12L)).thenReturn(Optional.of(resuelto));
        when(reporteRepository.bloquearParaResolver(13L)).thenReturn(Optional.of(valido));
        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(votoRepository.existeVoto(13L, 4L)).thenReturn(true);

        assertAll(
                () -> assertThrows(OperacionNoPermitidaException.class,
                        () -> votoService.votar(votante, 10L, local.getUbicacion(), 10.0, true)),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> votoService.votar(votante, 11L, local.getUbicacion(), 10.0, true)),
                () -> assertThrows(DatoInvalidoException.class,
                        () -> votoService.votar(votante, 12L, local.getUbicacion(), 10.0, true)),
                () -> assertThrows(VotoDuplicadoException.class,
                        () -> votoService.votar(votante, 13L, local.getUbicacion(), 10.0, false))
        );

        when(votoRepository.existeVoto(13L, 4L)).thenReturn(false);
        when(horarioService.nocheOperativa(ahora)).thenReturn(LocalDate.of(2026, 11, 27));
        when(votoRepository.contarDeUsuarioEnNoche(4L, LocalDate.of(2026, 11, 27))).thenReturn(20);

        assertThrows(LimiteVotosException.class,
                () -> votoService.votar(votante, 13L, local.getUbicacion(), 10.0, false));
    }

    @Test
    void descartaReporteValidoAlLlegarASaldoMenosDosYRecalcula() {
        Reporte r = reporte(20L, 3L, 10, EstadoReporte.VALIDO);
        when(reporteRepository.bloquearParaResolver(20L)).thenReturn(Optional.of(r));
        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(votoRepository.existeVoto(20L, 4L)).thenReturn(false);
        when(horarioService.nocheOperativa(ahora)).thenReturn(LocalDate.of(2026, 11, 27));
        when(votoRepository.contarDeUsuarioEnNoche(4L, LocalDate.of(2026, 11, 27))).thenReturn(0);
        when(usuarioRepository.buscarPorId(4L)).thenReturn(Optional.of(votante));
        when(votoRepository.guardar(any(Voto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(votoRepository.votosDelReporte(20L)).thenReturn(List.of(
                new Voto(1L, 20L, 5L, ahora.minusSeconds(60), false, new BigDecimal("1.00")),
                new Voto(2L, 20L, 4L, ahora, false, new BigDecimal("1.15"))
        ));

        Voto guardado = votoService.votar(votante, 20L, local.getUbicacion(), 10.0, false);

        assertEquals(EstadoReporte.DESCARTADO, r.getEstado());
        assertEquals(new BigDecimal("1.15"), guardado.getPeso());
        verify(reporteRepository).actualizarEstado(20L, EstadoReporte.DESCARTADO);
        verify(reputacionService).alResolver(r);
        verify(reporteService).recalcularYEvaluarAlertas(1L);
    }

    @Test
    void corroboraReporteSospechosoConDosConfirmacionesEnVeinteMinutos() {
        Reporte r = reporte(30L, 3L, 10, EstadoReporte.SOSPECHOSO);
        when(reporteRepository.bloquearParaResolver(30L)).thenReturn(Optional.of(r));
        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(votoRepository.existeVoto(30L, 4L)).thenReturn(false);
        when(horarioService.nocheOperativa(ahora)).thenReturn(LocalDate.of(2026, 11, 27));
        when(votoRepository.contarDeUsuarioEnNoche(4L, LocalDate.of(2026, 11, 27))).thenReturn(0);
        when(usuarioRepository.buscarPorId(4L)).thenReturn(Optional.of(votante));
        when(votoRepository.guardar(any(Voto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(votoRepository.votosDelReporte(30L)).thenReturn(List.of(
                new Voto(1L, 30L, 5L, ahora.minusSeconds(120), true, new BigDecimal("0.95")),
                new Voto(2L, 30L, 4L, ahora, true, new BigDecimal("1.15"))
        ));

        votoService.votar(votante, 30L, local.getUbicacion(), 10.0, true);

        assertEquals(EstadoReporte.CONSENSUADO, r.getEstado());
        verify(reporteRepository).actualizarEstado(30L, EstadoReporte.CONSENSUADO);
        verify(reputacionService).alResolver(r);
        verify(reporteService).recalcularYEvaluarAlertas(1L);
    }

    private Reporte reporte(long id, long usuarioId, int edadMin, EstadoReporte estado) {
        return new Reporte(id, usuarioId, 1L, ahora.minus(edadMin, ChronoUnit.MINUTES),
                LocalDate.of(2026, 11, 27), 3, 10, new BigDecimal("10.00"), null, 20.0, estado, null, null);
    }
}
