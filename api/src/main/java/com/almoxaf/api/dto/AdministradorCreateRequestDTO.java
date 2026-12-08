package com.almoxaf.api.dto;

/**
 * Corpo esperado em POST /api/administradores. O campo {@code usuario}
 * (login) não é informado aqui — é gerado automaticamente a partir do
 * {@code nome}, no formato "primeironome.ultimonome".
 *
 * <p>O campo {@code perfil} é opcional — quando omitido ou em branco, o
 * novo cadastro recebe perfil {@code COMUM}. Essa rota já exige que quem
 * está chamando seja ADMIN (ver {@code AuthFilter}), então enviar
 * {@code "ADMIN"} aqui cadastra mais um administrador master.</p>
 */
public class AdministradorCreateRequestDTO {

    private String nome;
    private String senha;
    private String perfil;

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }

    public String getPerfil() {
        return perfil;
    }

    public void setPerfil(String perfil) {
        this.perfil = perfil;
    }
}
