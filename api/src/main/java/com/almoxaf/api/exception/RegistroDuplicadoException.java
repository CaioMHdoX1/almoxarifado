package com.almoxaf.api.exception;

import jakarta.servlet.http.HttpServletResponse;

/**
 * Lançada ao tentar cadastrar um usuário com identificador já existente, ou
 * um equipamento com código (patrimônio) já existente. Pode carregar uma
 * sugestão de identificador alternativo livre.
 */
public class RegistroDuplicadoException extends ApiException {

    private final String sugestao;

    public RegistroDuplicadoException(String mensagem) {
        this(mensagem, null);
    }

    public RegistroDuplicadoException(String mensagem, String sugestao) {
        super(mensagem, HttpServletResponse.SC_CONFLICT);
        this.sugestao = sugestao;
    }

    /** Identificador alternativo livre, ou nulo. */
    public String getSugestao() {
        return sugestao;
    }
}
