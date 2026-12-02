package com.sucatanet.api.domain.exception;

/** Lançada quando um limite de tentativas (ex.: login) é excedido. Mapeada para HTTP 429. */
public class TentativasExcedidasException extends RuntimeException {
    public TentativasExcedidasException(String message) {
        super(message);
    }
}
