package com.almoxaf.api.exception;

import jakarta.servlet.http.HttpServletResponse;

/** Lançada quando usuário/senha não conferem, ou quando não há sessão válida. */
public class CredenciaisInvalidasException extends ApiException {

    public CredenciaisInvalidasException(String mensagem) {
        super(mensagem, HttpServletResponse.SC_UNAUTHORIZED);
    }
}
