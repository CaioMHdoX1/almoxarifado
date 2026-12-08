package com.almoxaf.api.exception;

import jakarta.servlet.http.HttpServletResponse;

/** Lançada quando a requisição está malformada ou faltam parâmetros obrigatórios (HTTP 400). */
public class RequisicaoInvalidaException extends ApiException {

    public RequisicaoInvalidaException(String mensagem) {
        super(mensagem, HttpServletResponse.SC_BAD_REQUEST);
    }
}
