package com.almoxaf.api.dto;

/** Formato de usuário (pessoa) que a API expõe publicamente. */
public class UsuarioResponseDTO {

    private Long id;
    private String nome;
    private String identificador;
    private String projeto;

    public UsuarioResponseDTO() {
    }

    public UsuarioResponseDTO(Long id, String nome, String identificador, String projeto) {
        this.id = id;
        this.nome = nome;
        this.identificador = identificador;
        this.projeto = projeto;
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

    public String getIdentificador() {
        return identificador;
    }

    public void setIdentificador(String identificador) {
        this.identificador = identificador;
    }

    public String getProjeto() {
        return projeto;
    }

    public void setProjeto(String projeto) {
        this.projeto = projeto;
    }
}
