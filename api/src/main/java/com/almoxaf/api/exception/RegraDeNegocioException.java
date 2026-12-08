package com.almoxaf.api.exception;

/**
 * Lançada quando uma regra de negócio é violada — ex.: tentar alocar um
 * equipamento que já está com outro usuário. Usa o status 422
 * (Unprocessable Entity): a requisição está bem formada, mas não pode ser
 * processada por causa de uma regra do domínio.
 */
public class RegraDeNegocioException extends ApiException {

    private static final int UNPROCESSABLE_ENTITY = 422;

    public RegraDeNegocioException(String mensagem) {
        super(mensagem, UNPROCESSABLE_ENTITY);
    }
}
