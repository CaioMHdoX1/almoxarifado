package com.almoxaf.api.repository;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.model.Movimentacao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acesso à tabela {@code alocacoes}, em dois grupos:
 * <ul>
 *   <li>consultas de "movimentação" (entregas e devoluções por período),
 *       usadas pelo {@code RelatorioService}; cada uma abre e fecha a própria
 *       conexão;</li>
 *   <li>operações de entrega/devolução usadas pelo {@code AlocacaoService}:
 *       {@code criar} (insere a alocação com {@code data_inicio = now()}),
 *       {@code buscarAtivaPorEquipamento} (alocação com {@code data_fim IS NULL})
 *       e {@code encerrar} (define {@code data_fim = now()}); recebem a
 *       {@link Connection} e a transação (commit/rollback) é do chamador.</li>
 * </ul>
 * A unicidade de alocação ativa por equipamento é garantida pelo índice
 * {@code idx_alocacao_ativa_unica} do banco (violação: SQLState 23505).
 */
public class AlocacaoRepository {

    /** Alocação em aberto (data_fim IS NULL) de um equipamento. */
    public record AlocacaoAtiva(long id, long usuarioId, String usuarioNome) {
    }

    /**
     * Insere uma alocação com data_inicio = now() e retorna o id gerado.
     * {@code alocacoes} não tem coluna de administrador; quem executou a
     * ação fica registrado pela auditoria. A transação é do chamador.
     */
    public long criar(Connection c, long equipamentoId, long usuarioId, long administradorId)
            throws SQLException {
        String sql = "INSERT INTO alocacoes (equipamento_id, usuario_id, data_inicio) "
                + "VALUES (?, ?, now()) RETURNING id";
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            stmt.setLong(1, equipamentoId);
            stmt.setLong(2, usuarioId);
            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public Optional<AlocacaoAtiva> buscarAtivaPorEquipamento(Connection c, long equipamentoId)
            throws SQLException {
        String sql = """
                SELECT a.id, a.usuario_id, u.nome AS usuario_nome
                FROM alocacoes a
                JOIN usuarios u ON u.id = a.usuario_id
                WHERE a.equipamento_id = ? AND a.data_fim IS NULL
                """;
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            stmt.setLong(1, equipamentoId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new AlocacaoAtiva(
                        rs.getLong("id"), rs.getLong("usuario_id"), rs.getString("usuario_nome")));
            }
        }
    }

    /** Encerra a alocação; retorna false se não havia alocação ativa com esse id. */
    public boolean encerrar(Connection c, long alocacaoId) throws SQLException {
        String sql = "UPDATE alocacoes SET data_fim = now() WHERE id = ? AND data_fim IS NULL";
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            stmt.setLong(1, alocacaoId);
            return stmt.executeUpdate() > 0;
        }
    }

    /** Equipamentos ENTREGUES no período (data_inicio dentro do intervalo). */
    public List<Movimentacao> listarEntregasNoPeriodo(OffsetDateTime inicio, OffsetDateTime fim) {
        String sql = """
                SELECT e.nome AS equipamento_nome, e.codigo AS equipamento_codigo,
                       u.nome AS usuario_nome, u.identificador AS usuario_identificador, a.data_inicio AS data
                FROM alocacoes a
                JOIN equipamentos e ON e.id = a.equipamento_id
                JOIN usuarios u ON u.id = a.usuario_id
                WHERE a.data_inicio >= ? AND a.data_inicio < ?
                ORDER BY a.data_inicio
                """;
        return listar(sql, inicio, fim);
    }

    /** Equipamentos DEVOLVIDOS no período (data_fim dentro do intervalo). */
    public List<Movimentacao> listarDevolucoesNoPeriodo(OffsetDateTime inicio, OffsetDateTime fim) {
        String sql = """
                SELECT e.nome AS equipamento_nome, e.codigo AS equipamento_codigo,
                       u.nome AS usuario_nome, u.identificador AS usuario_identificador, a.data_fim AS data
                FROM alocacoes a
                JOIN equipamentos e ON e.id = a.equipamento_id
                JOIN usuarios u ON u.id = a.usuario_id
                WHERE a.data_fim >= ? AND a.data_fim < ?
                ORDER BY a.data_fim
                """;
        return listar(sql, inicio, fim);
    }

    private List<Movimentacao> listar(String sql, OffsetDateTime inicio, OffsetDateTime fim) {
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setTimestamp(1, Timestamp.from(inicio.toInstant()));
            stmt.setTimestamp(2, Timestamp.from(fim.toInstant()));

            try (ResultSet rs = stmt.executeQuery()) {
                List<Movimentacao> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(new Movimentacao(
                            rs.getString("equipamento_nome"),
                            rs.getString("equipamento_codigo"),
                            rs.getString("usuario_nome"),
                            rs.getString("usuario_identificador"),
                            rs.getObject("data", OffsetDateTime.class)));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao consultar movimentações.", e);
        }
    }
}
