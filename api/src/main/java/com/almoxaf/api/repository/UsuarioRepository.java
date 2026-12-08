package com.almoxaf.api.repository;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.exception.RegistroDuplicadoException;
import com.almoxaf.api.model.Usuario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Acesso a dados de {@code usuarios} (pessoas que podem estar de posse de
 * um equipamento — não fazem login, ver {@link AdministradorRepository}
 * para isso).
 */
public class UsuarioRepository {

    public Usuario criar(String nome, String identificador, String projeto) {
        String sql = "INSERT INTO usuarios (nome, identificador, projeto) VALUES (?, ?, ?)";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, nome);
            stmt.setString(2, identificador);
            stmt.setString(3, projeto);
            stmt.executeUpdate();

            try (ResultSet chaves = stmt.getGeneratedKeys()) {
                chaves.next();
                long idGerado = chaves.getLong(1);
                return buscarPorId(idGerado)
                        .orElseThrow(() -> new IllegalStateException(
                                "Usuário recém-criado não encontrado (id=" + idGerado + ")."));
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new RegistroDuplicadoException("Já existe um usuário cadastrado com esse identificador.");
            }
            throw new IllegalStateException("Erro ao criar usuário.", e);
        }
    }

    public Optional<Usuario> buscarPorIdentificador(String identificador) {
        String sql = "SELECT id, nome, identificador, projeto, criado_em FROM usuarios WHERE identificador = ?";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setString(1, identificador);

            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(mapearLinha(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar usuário por identificador.", e);
        }
    }

    public Optional<Usuario> buscarPorId(long id) {
        try (Connection conexao = DataSourceProvider.getConnection()) {
            return buscarPorId(conexao, id);
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar usuário por id.", e);
        }
    }

    /**
     * Mesma busca, mas na conexão informada (não a abre nem a fecha), para uso
     * dentro de uma transação já aberta sem consumir outra conexão do pool.
     */
    public Optional<Usuario> buscarPorId(Connection conexao, long id) throws SQLException {
        String sql = "SELECT id, nome, identificador, projeto, criado_em FROM usuarios WHERE id = ?";

        try (PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setLong(1, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(mapearLinha(rs));
            }
        }
    }

    /** Busca por nome parcial, sem diferenciar maiúsculas/minúsculas. */
    public List<Usuario> buscarPorNomeContendo(String termo) {
        String sql = """
                SELECT id, nome, identificador, projeto, criado_em
                FROM usuarios
                WHERE LOWER(nome) LIKE LOWER(?)
                ORDER BY nome
                """;

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setString(1, "%" + termo + "%");

            try (ResultSet rs = stmt.executeQuery()) {
                List<Usuario> resultado = new ArrayList<>();
                while (rs.next()) {
                    resultado.add(mapearLinha(rs));
                }
                return resultado;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar usuários por nome.", e);
        }
    }

    /**
     * Verifica se a pessoa possui alocação, ativa ou histórica. Não filtra
     * {@code data_fim}: a remoção é bloqueada também para quem já devolveu algo.
     */
    public boolean possuiAlocacoes(long usuarioId) {
        String sql = "SELECT 1 FROM alocacoes WHERE usuario_id = ? LIMIT 1";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setLong(1, usuarioId);

            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao verificar alocações do usuário.", e);
        }
    }

    /**
     * Exclui fisicamente a pessoa. Se ainda houver alocação (FK RESTRICT),
     * o banco recusa com SQLSTATE 23503 e isso vira regra de negócio.
     */
    public void remover(long id) {
        String sql = "DELETE FROM usuarios WHERE id = ?";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setLong(1, id);
            stmt.executeUpdate();
        } catch (SQLException e) {
            if ("23503".equals(e.getSQLState())) {
                throw new RegraDeNegocioException("Não é possível remover: o usuário possui alocações registradas.");
            }
            throw new IllegalStateException("Erro ao remover usuário.", e);
        }
    }

    private Usuario mapearLinha(ResultSet rs) throws SQLException {
        Usuario usuario = new Usuario();
        usuario.setId(rs.getLong("id"));
        usuario.setNome(rs.getString("nome"));
        usuario.setIdentificador(rs.getString("identificador"));
        usuario.setProjeto(rs.getString("projeto"));
        usuario.setCriadoEm(rs.getObject("criado_em", OffsetDateTime.class));
        return usuario;
    }
}
