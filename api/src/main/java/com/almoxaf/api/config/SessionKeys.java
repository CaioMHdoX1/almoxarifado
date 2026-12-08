package com.almoxaf.api.config;

/** Nomes de atributos guardados na {@link jakarta.servlet.http.HttpSession}. */
public final class SessionKeys {

    /** Guarda o id (Long) do usuário/administrador autenticado na sessão atual. */
    public static final String ADMINISTRADOR_ID = "administradorId";

    /** Guarda o perfil ('ADMIN' ou 'COMUM') do usuário autenticado na sessão atual. */
    public static final String PERFIL = "perfil";

    private SessionKeys() {
    }
}
