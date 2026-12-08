package com.almoxaf.api.service;

import com.almoxaf.api.dto.EquipamentoResumoDTO;
import com.almoxaf.api.dto.IdentificadorPrevisaoDTO;
import com.almoxaf.api.dto.UsuarioComEquipamentosDTO;
import com.almoxaf.api.dto.UsuarioCreateRequestDTO;
import com.almoxaf.api.dto.UsuarioResponseDTO;
import com.almoxaf.api.exception.RecursoNaoEncontradoException;
import com.almoxaf.api.exception.RegistroDuplicadoException;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.exception.RequisicaoInvalidaException;
import com.almoxaf.api.mapper.EquipamentoMapper;
import com.almoxaf.api.mapper.UsuarioMapper;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final EquipamentoRepository equipamentoRepository;

    public UsuarioService() {
        this(new UsuarioRepository(), new EquipamentoRepository());
    }

    /** Construtor usado pelos testes, para injetar repositories mockados. */
    public UsuarioService(UsuarioRepository usuarioRepository, EquipamentoRepository equipamentoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.equipamentoRepository = equipamentoRepository;
    }

    private static final int LIMITE_IDENTIFICADOR = 100;

    public UsuarioResponseDTO criar(UsuarioCreateRequestDTO dados) {
        String nome = dados.getNome() != null ? dados.getNome().trim() : "";
        String identificador = dados.getIdentificador() != null ? dados.getIdentificador().trim() : "";
        String projeto = dados.getProjeto() != null ? dados.getProjeto().trim() : "";

        if (nome.length() < 3) {
            throw new RegraDeNegocioException("Informe o nome completo do usuário.");
        }
        if (nome.length() > 150) {
            throw new RegraDeNegocioException("Nome não pode ter mais de 150 caracteres.");
        }
        if (!GeradorIdentificador.formatoValido(identificador)) {
            throw new RegraDeNegocioException(
                    "Identificador inválido. Use o formato primeiro.ultimo (minúsculas, sem acentos).");
        }
        if (identificador.length() > LIMITE_IDENTIFICADOR) {
            throw new RegraDeNegocioException("Identificador excede 100 caracteres.");
        }
        if (projeto.isEmpty()) {
            throw new RegraDeNegocioException("Informe o projeto associado ao usuário.");
        }
        if (projeto.length() > 150) {
            throw new RegraDeNegocioException("Nome do projeto não pode ter mais de 150 caracteres.");
        }

        // Checagem "otimista" — dá uma mensagem melhor na maioria dos casos.
        // A proteção definitiva contra corrida entre requisições simultâneas
        // é a constraint UNIQUE do banco, reforçada no UsuarioRepository.criar.
        if (usuarioRepository.buscarPorIdentificador(identificador).isPresent()) {
            throw duplicado(nome, identificador);
        }

        Usuario usuarioCriado;
        try {
            usuarioCriado = usuarioRepository.criar(nome, identificador, projeto);
        } catch (RegistroDuplicadoException e) {
            if (e.getSugestao() != null) throw e;
            throw duplicado(nome, identificador);
        }
        return UsuarioMapper.paraResponseDTO(usuarioCriado);
    }

    /** Prevê o identificador de um nome e diz se está livre, com alternativa quando ocupado. */
    public IdentificadorPrevisaoDTO previsaoIdentificador(String nome) {
        Optional<String> gerado = GeradorIdentificador.gerar(nome);
        if (gerado.isEmpty()) {
            throw new RequisicaoInvalidaException("Informe nome e sobrenome.");
        }
        String identificador = gerado.get();
        if (identificador.length() > LIMITE_IDENTIFICADOR) {
            throw new RequisicaoInvalidaException("Identificador excede 100 caracteres.");
        }
        if (usuarioRepository.buscarPorIdentificador(identificador).isEmpty()) {
            return new IdentificadorPrevisaoDTO(identificador, true, null);
        }
        return new IdentificadorPrevisaoDTO(identificador, false, sugestaoLivre(nome, identificador));
    }

    private RegistroDuplicadoException duplicado(String nome, String identificador) {
        return new RegistroDuplicadoException(
                "Já existe um usuário cadastrado com esse identificador.",
                sugestaoLivre(nome, identificador));
    }

    /** Alternativa diferente do identificador base e ainda livre; nulo se não houver. */
    private String sugestaoLivre(String nome, String identificadorBase) {
        return GeradorIdentificador.sugerirAlternativa(nome)
                .filter(s -> !s.equals(identificadorBase))
                .filter(s -> usuarioRepository.buscarPorIdentificador(s).isEmpty())
                .orElse(null);
    }

    /**
     * Busca usuários por nome (parcial, sem diferenciar maiúsculas) e já
     * traz, para cada um, os equipamentos atualmente alocados a ele — é
     * exatamente o comportamento pedido na especificação do projeto.
     */
    public List<UsuarioComEquipamentosDTO> buscarPorNome(String termo) {
        if (termo == null || termo.isBlank()) {
            throw new RegraDeNegocioException("Informe um termo de busca.");
        }
        if (termo.length() > 150) {
            throw new RegraDeNegocioException("Termo de busca muito longo.");
        }

        List<Usuario> usuariosEncontrados = usuarioRepository.buscarPorNomeContendo(termo.trim());

        return usuariosEncontrados.stream()
                .map(usuario -> {
                    List<EquipamentoResumoDTO> equipamentos = equipamentoRepository
                            .listarPorUsuarioId(usuario.getId())
                            .stream()
                            .map(EquipamentoMapper::paraResumoDTO)
                            .toList();

                    return new UsuarioComEquipamentosDTO(
                            UsuarioMapper.paraResponseDTO(usuario),
                            equipamentos);
                })
                .toList();
    }

    /**
     * Remove fisicamente a pessoa. Bloqueia se ela tiver alocação (ativa ou
     * histórica). Retorna o usuário como estava antes da remoção, para o
     * controller registrar o snapshot na auditoria.
     */
    public Usuario remover(long id) {
        Usuario usuario = usuarioRepository.buscarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        if (usuarioRepository.possuiAlocacoes(id)) {
            throw new RegraDeNegocioException(
                    "Não é possível remover '" + usuario.getNome() + "': a pessoa possui alocações registradas.");
        }

        usuarioRepository.remover(id);
        return usuario;
    }
}
