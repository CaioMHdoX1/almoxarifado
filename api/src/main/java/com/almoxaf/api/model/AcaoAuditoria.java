package com.almoxaf.api.model;

import java.time.OffsetDateTime;

/**
 * Representa uma ação de modificação realizada no sistema, guardando os
 * dados anteriores e novos em formato JSON para fins de auditoria e rollback (desfazer).
 */
public class AcaoAuditoria {

    private Long id;
    private Long administradorId;
    private String administradorNome;
    private String tipoAcao;
    private Long equipamentoId;
    private String descricao;
    private String dadosAnteriores;
    private String dadosNovos;
    private boolean desfeita;
    private OffsetDateTime desfeitaEm;
    private OffsetDateTime criadoEm;

    public AcaoAuditoria() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAdministradorId() {
        return administradorId;
    }

    public void setAdministradorId(Long administradorId) {
        this.administradorId = administradorId;
    }

    public String getAdministradorNome() {
        return administradorNome;
    }

    public void setAdministradorNome(String administradorNome) {
        this.administradorNome = administradorNome;
    }

    public String getTipoAcao() {
        return tipoAcao;
    }

    public void setTipoAcao(String tipoAcao) {
        this.tipoAcao = tipoAcao;
    }

    public Long getEquipamentoId() {
        return equipamentoId;
    }

    public void setEquipamentoId(Long equipamentoId) {
        this.equipamentoId = equipamentoId;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getDadosAnteriores() {
        return dadosAnteriores;
    }

    public void setDadosAnteriores(String dadosAnteriores) {
        this.dadosAnteriores = dadosAnteriores;
    }

    public String getDadosNovos() {
        return dadosNovos;
    }

    public void setDadosNovos(String dadosNovos) {
        this.dadosNovos = dadosNovos;
    }

    public boolean isDesfeita() {
        return desfeita;
    }

    public void setDesfeita(boolean desfeita) {
        this.desfeita = desfeita;
    }

    public OffsetDateTime getDesfeitaEm() {
        return desfeitaEm;
    }

    public void setDesfeitaEm(OffsetDateTime desfeitaEm) {
        this.desfeitaEm = desfeitaEm;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(OffsetDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }
}
