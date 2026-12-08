package com.almoxaf.api.exception;

import jakarta.servlet.http.HttpServletResponse;

/** Lançada quando um usuário/equipamento buscado por id/código não existe. */
public class RecursoNaoEncontradoException extends ApiException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem, HttpServletResponse.SC_NOT_FOUND);
    }
}
