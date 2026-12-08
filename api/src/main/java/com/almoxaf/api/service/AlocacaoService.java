package com.almoxaf.api.service;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.dto.AlocacaoResultadoDTO;
import com.almoxaf.api.exception.RecursoNaoEncontradoException;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.Equipamento;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.AdministradorRepository;
import com.almoxaf.api.repository.AlocacaoRepository;
import com.almoxaf.api.repository.AlocacaoRepository.AlocacaoAtiva;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.repository.UsuarioRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/** Entrega e devolução de itens; cada operação roda em uma única transação. */
public class AlocacaoService {

    private static final String SQLSTATE_UNICIDADE = "23505";

    @FunctionalInterface
    public interface FornecedorConexao {
        Connection obter() throws SQLException;
    }

    private final EquipamentoRepository equipamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AlocacaoRepository alocacaoRepository;
    private final AdministradorRepository administradorRepository;
    private final AuditoriaService auditoriaService;
    private final FornecedorConexao fornecedorConexao;

    public AlocacaoService() {
        this(new EquipamentoRepository(), new UsuarioRepository(), new AlocacaoRepository(),
                new AdministradorRepository(), new AuditoriaService(), DataSourceProvider::getConnection);
    }

    public AlocacaoService(EquipamentoRepository equipamentoRepository, UsuarioRepository usuarioRepository,
                           AlocacaoRepository alocacaoRepository, AdministradorRepository administradorRepository,
                           AuditoriaService auditoriaService, FornecedorConexao fornecedorConexao) {
        this.equipamentoRepository = equipamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.alocacaoRepository = alocacaoRepository;
        this.administradorRepository = administradorRepository;
        this.auditoriaService = auditoriaService;
        this.fornecedorConexao = fornecedorConexao;
    }

    public AlocacaoResultadoDTO entregar(String codigo, long usuarioId, long administradorId) {
        Equipamento item = buscarItem(codigo);
        Usuario usuario = usuarioRepository.buscarPorId(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("usuário não encontrado"));
        String adminNome = nomeAdministrador(administradorId);

        try (Connection c = abrir()) {
            boolean autoCommitOriginal = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                Optional<AlocacaoAtiva> ativa = alocacaoRepository.buscarAtivaPorEquipamento(c, item.getId());
                if (ativa.isPresent()) {
                    throw new RegraDeNegocioException("já está com " + ativa.get().usuarioNome());
                }
                long alocacaoId = alocacaoRepository.criar(c, item.getId(), usuarioId, administradorId);
                auditoriaService.registrarEntrega(c, administradorId, adminNome, item.getId(), item.getNome(),
                        item.getCodigo(), usuarioId, usuario.getNome(), alocacaoId);
                c.commit();
            } catch (SQLException e) {
                desfazer(c);
                if (SQLSTATE_UNICIDADE.equals(e.getSQLState())) {
                    throw new RegraDeNegocioException("já está com " + quemEstaComItem(c, item.getId()));
                }
                throw erroGenerico(e);
            } catch (RuntimeException e) {
                desfazer(c);
                throw e;
            } finally {
                restaurar(c, autoCommitOriginal);
            }
        } catch (SQLException e) {
            throw erroGenerico(e);
        }
        return new AlocacaoResultadoDTO(item.getNome(), item.getCodigo(), usuario.getNome(), usuario.getIdentificador());
    }

    public AlocacaoResultadoDTO devolver(String codigo, long administradorId) {
        Equipamento item = buscarItem(codigo);
        String adminNome = nomeAdministrador(administradorId);
        Usuario usuario;

        try (Connection c = abrir()) {
            boolean autoCommitOriginal = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                AlocacaoAtiva ativa = alocacaoRepository.buscarAtivaPorEquipamento(c, item.getId())
                        .orElseThrow(() -> new RegraDeNegocioException("item não está alocado"));
                usuario = usuarioRepository.buscarPorId(c, ativa.usuarioId())
                        .orElseThrow(() -> new RecursoNaoEncontradoException("usuário não encontrado"));
                if (!alocacaoRepository.encerrar(c, ativa.id())) {
                    throw new RegraDeNegocioException("item não está alocado");
                }
                auditoriaService.registrarDevolucao(c, administradorId, adminNome, item.getId(), item.getNome(),
                        item.getCodigo(), ativa.usuarioId(), usuario.getNome(), ativa.id());
                c.commit();
            } catch (SQLException e) {
                desfazer(c);
                throw erroGenerico(e);
            } catch (RuntimeException e) {
                desfazer(c);
                throw e;
            } finally {
                restaurar(c, autoCommitOriginal);
            }
        } catch (SQLException e) {
            throw erroGenerico(e);
        }
        return new AlocacaoResultadoDTO(item.getNome(), item.getCodigo(), usuario.getNome(), usuario.getIdentificador());
    }

    private Equipamento buscarItem(String codigo) {
        String limpo = codigo == null ? "" : codigo.trim();
        Equipamento item = equipamentoRepository.buscarPorCodigo(limpo)
                .orElseThrow(() -> new RecursoNaoEncontradoException("equipamento não encontrado"));
        if ("almoxarifado".equals(item.getTipo())) {
            throw new RegraDeNegocioException("item controlado por quantidade, não pode ser alocado");
        }
        return item;
    }

    private String nomeAdministrador(long administradorId) {
        return administradorRepository.buscarPorId(administradorId)
                .map(a -> a.getNome())
                .orElse("administrador " + administradorId);
    }

    private String quemEstaComItem(Connection c, long equipamentoId) {
        try {
            return alocacaoRepository.buscarAtivaPorEquipamento(c, equipamentoId)
                    .map(AlocacaoAtiva::usuarioNome)
                    .orElse("outra pessoa");
        } catch (SQLException e) {
            return "outra pessoa";
        }
    }

    private Connection abrir() throws SQLException {
        return fornecedorConexao.obter();
    }

    private void desfazer(Connection c) {
        try {
            c.rollback();
        } catch (SQLException ignorada) {
            // a falha original é a que importa
        }
    }

    private void restaurar(Connection c, boolean autoCommit) {
        try {
            c.setAutoCommit(autoCommit);
        } catch (SQLException ignorada) {
            // conexão será fechada em seguida
        }
    }

    private IllegalStateException erroGenerico(SQLException e) {
        return new IllegalStateException("Erro ao processar a movimentação do item.", e);
    }
}
