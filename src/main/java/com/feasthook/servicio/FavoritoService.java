package com.feasthook.servicio;

import com.feasthook.excepcion.DatoInvalidoException;
import com.feasthook.excepcion.OperacionNoPermitidaException;
import com.feasthook.modelo.Local;
import com.feasthook.modelo.Rol;
import com.feasthook.modelo.Usuario;
import com.feasthook.persistencia.FavoritoRepository;
import com.feasthook.persistencia.LocalRepository;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestión de locales favoritos de un usuario (RF-20, CU-07).
 */
public class FavoritoService {

    private final FavoritoRepository favoritoRepository;
    private final LocalRepository localRepository;
    private final Clock reloj;

    public FavoritoService(FavoritoRepository favoritoRepository,
                           LocalRepository localRepository,
                           Clock reloj) {
        this.favoritoRepository = favoritoRepository;
        this.localRepository = localRepository;
        this.reloj = reloj;
    }

    public boolean esFavorito(long usuarioId, long localId) {
        return favoritoRepository.esFavorito(usuarioId, localId);
    }

    public boolean alternar(Usuario usuario, long localId) {
        if (usuario == null || usuario.getRol() == Rol.PROMOTOR) {
            throw new OperacionNoPermitidaException("Tu cuenta no puede marcar locales favoritos");
        }
        localRepository.buscarPorId(localId)
                .filter(Local::isActivo)
                .orElseThrow(() -> new DatoInvalidoException("Local no encontrado"));

        if (favoritoRepository.esFavorito(usuario.getId(), localId)) {
            favoritoRepository.eliminar(usuario.getId(), localId);
            return false;
        }
        favoritoRepository.agregar(usuario.getId(), localId, reloj.instant());
        return true;
    }

    public void quitar(Usuario usuario, long localId) {
        if (usuario == null) {
            return;
        }
        favoritoRepository.eliminar(usuario.getId(), localId);
    }

    public List<Local> listarFavoritos(long usuarioId) {
        List<Local> resultado = new ArrayList<>();
        for (Long id : favoritoRepository.listarLocalesFavoritos(usuarioId)) {
            localRepository.buscarPorId(id).ifPresent(resultado::add);
        }
        return resultado;
    }
}
