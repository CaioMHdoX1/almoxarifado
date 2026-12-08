package com.almoxaf.api.service;

import com.almoxaf.api.dto.AdministradorResponseDTO;
import com.almoxaf.api.exception.CredenciaisInvalidasException;
import com.almoxaf.api.mapper.AdministradorMapper;
import com.almoxaf.api.model.Administrador;
import com.almoxaf.api.repository.AdministradorRepository;
import com.almoxaf.api.util.PasswordHasher;

import java.util.Optional;

public class AuthService {

    private final AdministradorRepository administradorRepository;

    public AuthService() {
        this(new AdministradorRepository());
    }

    /** Construtor usado pelos testes, para injetar um repository mockado. */
    public AuthService(AdministradorRepository administradorRepository) {
        this.administradorRepository = administradorRepository;
    }

    /**
     * Valida usuário/senha e devolve os dados públicos do administrador
     * autenticado. Não abre a sessão HTTP aqui — isso é responsabilidade do
     * {@code AuthServlet} (camada que conhece {@code HttpServletRequest}).
     */
    public AdministradorResponseDTO autenticar(String usuario, String senha) {
        if (usuario == null || usuario.isBlank() || senha == null || senha.isBlank()) {
            throw new CredenciaisInvalidasException("Informe usuário e senha.");
        }

        Optional<Administrador> encontrado = administradorRepository.buscarPorUsuario(usuario.trim());

        // Mensagem genérica de propósito: não revelar se o problema foi o
        // usuário ou a senha (evita enumeration attack — descobrir quais
        // usuários existem cadastrados por tentativa e erro).
        Administrador administrador = encontrado
                .filter(a -> PasswordHasher.verificar(senha, a.getSenhaHash()))
                .orElseThrow(() -> new CredenciaisInvalidasException("Usuário ou senha inválidos."));

        return AdministradorMapper.paraResponseDTO(administrador);
    }
}
