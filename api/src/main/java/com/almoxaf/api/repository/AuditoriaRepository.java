package com.almoxaf.api.repository;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.model.AcaoAuditoria;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AuditoriaRepository {

    private static final String SQL_INSERIR = """
            INSERT INTO acoes_auditoria
                (administrador_id, administrador_nome, tipo_acao, equipamento_id, descricao, dados_anteriores, dados_novos)
            VALUES (?, ?, ?, ?, ?, ?::jsonb, ?::jsonb)
            """;

    private static void vincular(PreparedStatement stmt, long adminId, String adminNome, String tipoAcao,
                                 Long equipamentoId, String descricao,
                                 String dadosAnteriores, String dadosNovos) throws SQLException {
        stmt.setLong(1, adminId);
        stmt.setString(2, adminNome);
        stmt.setString(3, tipoAcao);
        if (equipamentoId != null) {
            stmt.setLong(4, equipamentoId);
        } else {
            stmt.setNull(4, Types.BIGINT);
        }
        stmt.setString(5, descricao);
        if (dadosAnteriores != null) {
            stmt.setString(6, dadosAnteriores);
        } else {
            stmt.setNull(6, Types.OTHER);
        }
        if (dadosNovos != null) {
            stmt.setString(7, dadosNovos);
        } else {
            stmt.setNull(7, Types.OTHER);
        }
    }

    public AcaoAuditoria registrar(long adminId, String adminNome, String tipoAcao,
                                  Long equipamentoId, String descricao,
                                  String dadosAnteriores, String dadosNovos) {
        String sql = SQL_INSERIR;

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            vincular(stmt, adminId, adminNome, tipoAcao, equipamentoId, descricao, dadosAnteriores, dadosNovos);

            stmt.executeUpdate();

            try (ResultSet chaves = stmt.getGeneratedKeys()) {
                chaves.next();
                long id = chaves.getLong(1);
                return buscarPorId(id).orElseThrow();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao registrar ação de auditoria.", e);
        }
    }

    /** Insere a ação na conexão do chamador (participa da transação dele). */
    public void registrarNaTransacao(Connection conexao, long adminId, String adminNome, String tipoAcao,
                                     Long equipamentoId, String descricao,
                                     String dadosAnteriores, String dadosNovos) throws SQLException {
        try (PreparedStatement stmt = conexao.prepareStatement(SQL_INSERIR)) {
            vincular(stmt, adminId, adminNome, tipoAcao, equipamentoId, descricao, dadosAnteriores, dadosNovos);
            stmt.executeUpdate();
        }
    }

    public Optional<AcaoAuditoria> buscarPorId(long id) {
        String sql = "SELECT * FROM acoes_auditoria WHERE id = ?";
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(mapearLinha(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar ação de auditoria por id.", e);
        }
    }

    public List<AcaoAuditoria> listarRecentes(int limite) {
        String sql = "SELECT * FROM acoes_auditoria ORDER BY criado_em DESC LIMIT ?";
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setInt(1, limite);
            try (ResultSet rs = stmt.executeQuery()) {
                List<AcaoAuditoria> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(mapearLinha(rs));
                }
                return lista;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar ações de auditoria.", e);
        }
    }

    public void marcarComoDesfeita(long id) {
        String sql = "UPDATE acoes_auditoria SET desfeita = true, desfeita_em = now() WHERE id = ?";
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setLong(1, id);
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao marcar ação como desfeita.", e);
        }
    }

    private AcaoAuditoria mapearLinha(ResultSet rs) throws SQLException {
        AcaoAuditoria a = new AcaoAuditoria();
        a.setId(rs.getLong("id"));
        a.setAdministradorId(rs.getLong("administrador_id"));
        a.setAdministradorNome(rs.getString("administrador_nome"));
        a.setTipoAcao(rs.getString("tipo_acao"));

        long eqId = rs.getLong("equipamento_id");
        a.setEquipamentoId(rs.wasNull() ? null : eqId);

        a.setDescricao(rs.getString("descricao"));
        a.setDadosAnteriores(rs.getString("dados_anteriores"));
        a.setDadosNovos(rs.getString("dados_novos"));
        a.setDesfeita(rs.getBoolean("desfeita"));
        a.setDesfeitaEm(rs.getObject("desfeita_em", OffsetDateTime.class));
        a.setCriadoEm(rs.getObject("criado_em", OffsetDateTime.class));
        return a;
    }
}
