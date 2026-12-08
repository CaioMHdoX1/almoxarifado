package com.almoxaf.api.dto;

public class AdministradorResponseDTO {

    private Long id;
    private String nome;
    private String usuario;
    private String perfil;

    public AdministradorResponseDTO() {
    }

    public AdministradorResponseDTO(Long id, String nome, String usuario, String perfil) {
        this.id = id;
        this.nome = nome;
        this.usuario = usuario;
        this.perfil = perfil;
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

    public String getPerfil() {
        return perfil;
    }

    public void setPerfil(String perfil) {
        this.perfil = perfil;
    }
}
