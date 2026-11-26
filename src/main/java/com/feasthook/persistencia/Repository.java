package com.feasthook.persistencia;

import java.util.Optional;

public interface Repository<T, ID> {

    Optional<T> buscarPorId(ID id);

    T guardar(T entidad);
}
