package com.almoxaf.api.dto;

import java.time.OffsetDateTime;

public class MovimentacaoDTO {

    private String equipamentoNome;
    private String equipamentoCodigo;
    private String usuarioNome;
    private String usuarioIdentificador;
    private OffsetDateTime data;

    public MovimentacaoDTO() {
    }

    public MovimentacaoDTO(String equipamentoNome, String equipamentoCodigo, String usuarioNome,
                            String usuarioIdentificador, OffsetDateTime data) {
        this.equipamentoNome = equipamentoNome;
        this.equipamentoCodigo = equipamentoCodigo;
        this.usuarioNome = usuarioNome;
        this.usuarioIdentificador = usuarioIdentificador;
        this.data = data;
    }

    public String getEquipamentoNome() {
        return equipamentoNome;
    }

    public void setEquipamentoNome(String equipamentoNome) {
        this.equipamentoNome = equipamentoNome;
    }

    public String getEquipamentoCodigo() {
        return equipamentoCodigo;
    }

    public void setEquipamentoCodigo(String equipamentoCodigo) {
        this.equipamentoCodigo = equipamentoCodigo;
    }

    public String getUsuarioNome() {
        return usuarioNome;
    }

    public void setUsuarioNome(String usuarioNome) {
        this.usuarioNome = usuarioNome;
    }

    public String getUsuarioIdentificador() {
        return usuarioIdentificador;
    }

    public void setUsuarioIdentificador(String usuarioIdentificador) {
        this.usuarioIdentificador = usuarioIdentificador;
    }

    public OffsetDateTime getData() {
        return data;
    }

    public void setData(OffsetDateTime data) {
        this.data = data;
    }
}
