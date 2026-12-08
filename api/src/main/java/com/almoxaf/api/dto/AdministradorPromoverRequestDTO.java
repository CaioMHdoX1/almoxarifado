package com.almoxaf.api.dto;

/** Corpo esperado em PUT /api/administradores/{id}/perfil — {"perfil": "ADMIN"}. */
public class AdministradorPromoverRequestDTO {

    private String perfil;

    public String getPerfil() {
        return perfil;
    }

    public void setPerfil(String perfil) {
        this.perfil = perfil;
    }
}
