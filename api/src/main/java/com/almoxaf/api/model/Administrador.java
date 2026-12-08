package com.almoxaf.api.model;

import java.time.OffsetDateTime;

/**
 * Espelha a tabela {@code administradores} — é quem FAZ LOGIN no sistema.
 * Separado de propósito de {@link Usuario} (que são as pessoas que ficam
 * de posse de um equipamento, mas nunca logam). Múltiplos administradores
 * podem existir; o campo {@code usuario} é o login, gerado a partir do nome
 * (ver {@link com.almoxaf.api.util.UsernameGenerator}).
 */
public class Administrador {

    private Long id;
    private String nome;
    private String usuario;
    private String senhaHash;
    private String perfil;
    private OffsetDateTime criadoEm;

    public Administrador() {
    }

    public Administrador(Long id, String nome, String usuario, String senhaHash, String perfil, OffsetDateTime criadoEm) {
        this.id = id;
        this.nome = nome;
        this.usuario = usuario;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.criadoEm = criadoEm;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public void setSenhaHash(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public String getPerfil() {
        return perfil;
    }

    public void setPerfil(String perfil) {
        this.perfil = perfil;
    }

    public OffsetDateTime getCriadoEm() {
        return criadoEm;
    }

    public void setCriadoEm(OffsetDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }
}
