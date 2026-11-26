package com.feasthook.excepcion;

public class LimiteVotosException extends ReglaNegocioException {

    public LimiteVotosException(int maximo) {
        super("Has alcanzado el límite de " + maximo + " votos en esta noche operativa");
    }
}
