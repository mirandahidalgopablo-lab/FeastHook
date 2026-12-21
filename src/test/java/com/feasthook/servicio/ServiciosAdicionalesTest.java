package com.feasthook.servicio;

import com.feasthook.config.Configuracion;
import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.excepcion.SolapeTramoException;
import com.feasthook.modelo.Alerta;
import com.feasthook.modelo.Coordenada;
import com.feasthook.modelo.EstadoCuenta;
import com.feasthook.modelo.EstadoLocal;
import com.feasthook.modelo.EstadoReporte;
import com.feasthook.modelo.Horario;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Reporte;
import com.feasthook.modelo.Reputacion;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.TipoAlerta;
import com.feasthook.modelo.TipoLocal;
import com.feasthook.modelo.TramoPrecio;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.AlertaRepository;
import com.feasthook.persistencia.FavoritoRepository;
import com.feasthook.persistencia.HorarioRepository;
import com.feasthook.persistencia.LocalRepository;
import com.feasthook.persistencia.NotificacionRepository;
import com.feasthook.persistencia.TramoPrecioRepository;
import com.feasthook.persistencia.jdbc.TransactionManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiciosAdicionalesTest {

    @Mock private LocalRepository localRepository;
    @Mock private HorarioRepository horarioRepository;
    @Mock private TramoPrecioRepository tramoRepository;
    @Mock private AlertaRepository alertaRepository;
    @Mock private NotificacionRepository notificacionRepository;
    @Mock private FavoritoRepository favoritoRepository;
    @Mock private LocalService localService;
    @Mock private TransactionManager transactionManager;

    @Test
    void tramoPrecioServiceValidaPermisosSolapesYHuecos() {
        TramoPrecioService service = new TramoPrecioService(localRepository, horarioRepository, tramoRepository);
        Usuario promotor = new Usuario(2L, "prom", "p@feasthook.es", "h", Rol.PROMOTOR,
                Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, Instant.now());
        Usuario otro = new Usuario(9L, "otro", "o@feasthook.es", "h", Rol.PROMOTOR,
                Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, Instant.now());
        Local local = new Local(1L, "Sala", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda", 300, true, 2L);
        Horario viernes = new Horario(1L, 1L, DayOfWeek.FRIDAY, LocalTime.of(23, 0), LocalTime.of(6, 0));
        TramoPrecio existente = new TramoPrecio(10L, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(23, 0), LocalTime.of(2, 0), new BigDecimal("10.00"), 1);

        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(horarioRepository.buscarPorLocalYDia(1L, DayOfWeek.FRIDAY)).thenReturn(Optional.of(viernes));
        when(tramoRepository.listarPorLocalYDia(1L, DayOfWeek.FRIDAY)).thenReturn(List.of(existente));

        TramoPrecio solapado = new TramoPrecio(null, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(1, 0), LocalTime.of(4, 0), new BigDecimal("12.00"), 1);
        TramoPrecio fuera = new TramoPrecio(null, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(2, 0), LocalTime.of(7, 0), new BigDecimal("12.00"), 1);
        TramoPrecio negativo = new TramoPrecio(null, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(2, 0), LocalTime.of(6, 0), new BigDecimal("-1.00"), 0);

        List<String> huecos = service.detectarHuecos(1L, DayOfWeek.FRIDAY);

        assertAll(
                () -> assertThrows(OperacionNoPermitidaException.class, () -> service.guardar(otro, solapado)),
                () -> assertThrows(DatoInvalidoException.class, () -> service.guardar(promotor, negativo)),
                () -> assertThrows(DatoInvalidoException.class, () -> service.guardar(promotor, fuera)),
                () -> assertThrows(SolapeTramoException.class, () -> service.guardar(promotor, solapado)),
                () -> assertEquals(List.of("02:00–06:00"), huecos),
                () -> assertThrows(DatoInvalidoException.class, () -> service.validarCobertura(1L, DayOfWeek.FRIDAY))
        );
    }

    @Test
    void tramoPrecioServiceImpideEliminarTramoDeOtroLocal() {
        TramoPrecioService service = new TramoPrecioService(localRepository, horarioRepository, tramoRepository);
        Usuario promotor = new Usuario(2L, "prom", "p@feasthook.es", "h", Rol.PROMOTOR,
                Reputacion.inicial(), EstadoCuenta.ACTIVA, null, false, null, Instant.now());
        Local local = new Local(1L, "Sala", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda", 300, true, 2L);
        TramoPrecio propio = new TramoPrecio(10L, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(23, 0), LocalTime.of(2, 0), new BigDecimal("10.00"), 1);

        when(localRepository.buscarPorId(1L)).thenReturn(Optional.of(local));
        when(tramoRepository.listarPorLocal(1L)).thenReturn(List.of(propio));

        assertThrows(OperacionNoPermitidaException.class, () -> service.eliminar(promotor, 1L, 999L));
        service.eliminar(promotor, 1L, 10L);
        verify(tramoRepository).eliminar(10L);
    }

    @Test
    void alertaServiceAbreDiscrepanciaDePrecioCuandoTresAutoresSuperanDiezPorCiento() {
        Instant ahora = Instant.parse("2026-11-28T01:00:00Z");
        AlertaService service = new AlertaService(
                alertaRepository, notificacionRepository, favoritoRepository, localRepository,
                localService, transactionManager, new Configuracion(), Clock.fixed(ahora, ZoneOffset.UTC));
        Local local = new Local(1L, "Sala", TipoLocal.DISCOTECA,
                new Coordenada(37.3992, -5.9936), "Alameda", 300, true, 2L);
        TramoPrecio oficial = new TramoPrecio(1L, 1L, DayOfWeek.FRIDAY,
                LocalTime.of(23, 0), LocalTime.of(6, 0), new BigDecimal("10.00"), 1);

        doAnswer(inv -> { ((Runnable) inv.getArgument(0)).run(); return null; })
                .when(transactionManager).enTransaccion(any(Runnable.class));
        when(localRepository.bloquearPorId(1L)).thenReturn(Optional.of(local));
        when(localService.tramoVigente(any(Long.class), any())).thenReturn(Optional.of(oficial));
        when(alertaRepository.buscarActiva(1L, TipoAlerta.DISCREPANCIA_PRECIO)).thenReturn(Optional.empty());
        when(alertaRepository.guardar(any(Alerta.class))).thenAnswer(inv -> {
            Alerta a = inv.getArgument(0);
            a.setId(5L);
            return a;
        });
        when(favoritoRepository.listarUsuariosConFavorito(1L)).thenReturn(List.of(3L));

        List<Reporte> reportes = List.of(
                reportePrecio(1L, ahora.minusSeconds(300), "12.00"),
                reportePrecio(2L, ahora.minusSeconds(200), "12.00"),
                reportePrecio(3L, ahora.minusSeconds(100), "12.50")
        );

        service.evaluar(local, EstadoLocal.sinDatos(0, 0), reportes);

        verify(alertaRepository).guardar(any(Alerta.class));
        verify(notificacionRepository).guardar(any());
    }

    @Test
    void alertaServiceDetectaDiscrepanciaExactaDelDiezPorCientoConPrecioCatorceEuros() {
        Instant ahora = Instant.parse("2026-11-28T01:00:00Z");
        AlertaService service = new AlertaService(
                alertaRepository, notificacionRepository, favoritoRepository, localRepository,
                localService, transactionManager, new Configuracion(), Clock.fixed(ahora, ZoneOffset.UTC));
        Local local = new Local(4L, "Club Amor de Dios", TipoLocal.DISCOTECA,
                new Coordenada(37.3974, -5.9921), "C/ Amor de Dios, 25", 320, true, null);
        TramoPrecio oficial = new TramoPrecio(1L, 4L, DayOfWeek.FRIDAY,
                LocalTime.of(1, 30), LocalTime.of(6, 0), new BigDecimal("14.00"), 1);

        doAnswer(inv -> { ((Runnable) inv.getArgument(0)).run(); return null; })
                .when(transactionManager).enTransaccion(any(Runnable.class));
        when(localRepository.bloquearPorId(4L)).thenReturn(Optional.of(local));
        when(localService.tramoVigente(any(Long.class), any())).thenReturn(Optional.of(oficial));
        when(alertaRepository.buscarActiva(4L, TipoAlerta.DISCREPANCIA_PRECIO)).thenReturn(Optional.empty());
        when(alertaRepository.guardar(any(Alerta.class))).thenAnswer(inv -> {
            Alerta a = inv.getArgument(0);
            a.setId(6L);
            return a;
        });

        // 14.00 * 1.10 = 15.40 exactos (en IEEE 754 double resulta 15.400000000000002)
        List<Reporte> reportes = List.of(
                reportePrecio(1L, ahora.minusSeconds(300), "15.40"),
                reportePrecio(2L, ahora.minusSeconds(200), "15.40"),
                reportePrecio(3L, ahora.minusSeconds(100), "15.40")
        );

        service.evaluar(local, EstadoLocal.sinDatos(0, 0), reportes);

        verify(alertaRepository).guardar(any(Alerta.class));
    }

    private Reporte reportePrecio(long usuarioId, Instant instante, String entrada) {
        return new Reporte(null, usuarioId, 1L, instante, LocalDate.of(2026, 11, 27),
                3, 10, new BigDecimal(entrada), null, 10.0, EstadoReporte.VALIDO, null, null);
    }
}
