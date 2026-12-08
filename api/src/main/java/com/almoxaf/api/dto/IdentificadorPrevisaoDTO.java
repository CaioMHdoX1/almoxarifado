package com.almoxaf.api.dto;

/** Resposta de GET /api/usuarios/identificador: previsão do identificador para um nome. */
public class IdentificadorPrevisaoDTO {

    private final String identificador;
    private final boolean disponivel;
    private final String sugestao;

    public IdentificadorPrevisaoDTO(String identificador, boolean disponivel, String sugestao) {
        this.identificador = identificador;
        this.disponivel = disponivel;
        this.sugestao = sugestao;
    }

    public String getIdentificador() {
        return identificador;
    }

    public boolean isDisponivel() {
        return disponivel;
    }

    /** Alternativa livre quando o identificador está ocupado; pode ser nulo. */
    public String getSugestao() {
        return sugestao;
    }
}
