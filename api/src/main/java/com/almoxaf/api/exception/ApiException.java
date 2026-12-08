package com.almoxaf.api.exception;

/**
 * Exceção base de todas as exceções "esperadas" da API (erros de negócio,
 * não de bug). Cada subclasse já sabe qual status HTTP deve gerar, então o
 * controller não precisa de um bloco gigante de if/else — só captura
 * {@link ApiException} e usa {@link #getHttpStatus()}.
 */
public abstract class ApiException extends RuntimeException {

    private final int httpStatus;

    protected ApiException(String message, int httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
