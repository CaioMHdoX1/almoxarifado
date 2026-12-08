package com.almoxaf.api.exception;

/** Lançada quando um IP excede o limite de tentativas de login em um período. */
public class MuitasTentativasException extends ApiException {

    private static final int TOO_MANY_REQUESTS = 429;

    public MuitasTentativasException(String mensagem) {
        super(mensagem, TOO_MANY_REQUESTS);
    }
}
