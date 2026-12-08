package com.almoxaf.api.service;

import com.almoxaf.api.dto.AdministradorCreateRequestDTO;
import com.almoxaf.api.dto.AdministradorResponseDTO;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.mapper.AdministradorMapper;
import com.almoxaf.api.model.Administrador;
import com.almoxaf.api.repository.AdministradorRepository;
import com.almoxaf.api.util.PasswordHasher;
import com.almoxaf.api.util.PasswordPolicy;
import com.almoxaf.api.util.UsernameGenerator;

import java.util.List;
import java.util.Set;

/**
 * Cadastro de administradores. Qualquer administrador já autenticado pode
 * cadastrar outro (a rota exige sessão — ver {@code AdministradorServlet} +
 * {@code AuthFilter}); não existe cadastro público/anônimo.
 */
public class AdministradorService {

    private static final Set<String> PERFIS_VALIDOS = Set.of("ADMIN", "COMUM");

    private final AdministradorRepository administradorRepository;

    public AdministradorService() {
        this(new AdministradorRepository());
    }

    /** Construtor usado pelos testes, para injetar um repository mockado. */
    public AdministradorService(AdministradorRepository administradorRepository) {
        this.administradorRepository = administradorRepository;
    }

    /**
     * Cria um novo administrador. O usuário (login) é gerado automaticamente
     * a partir do nome — primeiro.último, em minúsculas e sem acentos — com
     * sufixo numérico se já existir alguém com o mesmo usuário gerado.
     */
    public AdministradorResponseDTO criar(AdministradorCreateRequestDTO dados) {
        String nome = dados.getNome() != null ? dados.getNome().trim() : "";
        String senha = dados.getSenha();

        if (nome.length() < 2) {
            throw new RegraDeNegocioException("Informe o nome do administrador.");
        }
        if (nome.length() > 150) {
            throw new RegraDeNegocioException("Nome não pode ter mais de 150 caracteres.");
        }
        if (nome.trim().split("\\s+").length < 2) {
            throw new RegraDeNegocioException(
                    "Informe nome e sobrenome — o usuário de login é gerado a partir dos dois.");
        }

        PasswordPolicy.validar(senha);

        String perfil = normalizarPerfil(dados.getPerfil());

        String usuario = UsernameGenerator.gerarDisponivel(nome,
                candidato -> administradorRepository.buscarPorUsuario(candidato).isPresent());

        String senhaHash = PasswordHasher.hash(senha);

        // Perfil vem da requisição (padrão "COMUM" quando omitido/inválido é
        // rejeitado antes de chegar aqui). Só quem já é ADMIN alcança esta
        // rota — ver AuthFilter, que restringe todo /api/administradores —
        // então pedir perfil "ADMIN" aqui cadastra mais um administrador
        // master, de propósito: o sistema deixou de ter um único admin fixo.
        Administrador criado = administradorRepository.criar(nome, usuario, senhaHash, perfil);
        return AdministradorMapper.paraResponseDTO(criado);
    }

    /**
     * Promove um administrador existente (perfil {@code COMUM}) a
     * administrador master (perfil {@code ADMIN}). Só promove — não existe
     * caminho de rebaixamento por aqui, de propósito: isso evita que essa
     * mesma rota seja usada para esvaziar o sistema de administradores
     * master (ver {@link #remover}, que já bloqueia excluir um ADMIN).
     */
    public AdministradorResponseDTO promoverParaAdmin(long id) {
        Administrador admin = administradorRepository.buscarPorId(id)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário não encontrado."));

        if ("ADMIN".equals(admin.getPerfil())) {
            throw new RegraDeNegocioException("Esse usuário já é administrador master.");
        }

        administradorRepository.atualizarPerfil(id, "ADMIN");
        admin.setPerfil("ADMIN");
        return AdministradorMapper.paraResponseDTO(admin);
    }

    public void remover(long id) {
        Administrador admin = administradorRepository.buscarPorId(id)
                .orElseThrow(() -> new RegraDeNegocioException("Usuário não encontrado."));

        if ("ADMIN".equals(admin.getPerfil())) {
            throw new RegraDeNegocioException("Não é permitido remover o administrador principal.");
        }

        administradorRepository.remover(id);
    }

    public List<AdministradorResponseDTO> listar() {
        return administradorRepository.listarTodos().stream()
                .map(AdministradorMapper::paraResponseDTO)
                .toList();
    }

    private String normalizarPerfil(String perfilBruto) {
        if (perfilBruto == null || perfilBruto.isBlank()) {
            return "COMUM";
        }
        String perfil = perfilBruto.trim().toUpperCase();
        if (!PERFIS_VALIDOS.contains(perfil)) {
            throw new RegraDeNegocioException("Perfil inválido. Use ADMIN ou COMUM.");
        }
        return perfil;
    }
}
