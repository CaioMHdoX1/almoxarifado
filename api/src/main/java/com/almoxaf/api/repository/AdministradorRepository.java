package com.almoxaf.api.repository;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.exception.RegistroDuplicadoException;
import com.almoxaf.api.model.Administrador;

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
 * Acesso a dados de {@code administradores}. Suporta múltiplos
 * administradores cadastrados pela aplicação (ver {@code AdministradorServlet}
 * / {@code AdministradorService}) — não é mais um sistema de administrador
 * único provisionado só via seed.
 */
public class AdministradorRepository {

    public Optional<Administrador> buscarPorUsuario(String usuario) {
        String sql = "SELECT id, nome, usuario, senha_hash, perfil, criado_em FROM administradores WHERE usuario = ?";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setString(1, usuario);

            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(mapearLinha(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar administrador por usuário.", e);
        }
    }

    public Optional<Administrador> buscarPorId(long id) {
        String sql = "SELECT id, nome, usuario, senha_hash, perfil, criado_em FROM administradores WHERE id = ?";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setLong(1, id);

            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(mapearLinha(rs));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao buscar administrador por id.", e);
        }
    }

    /** Cria um novo administrador ou usuário comum. */
    public Administrador criar(String nome, String usuario, String senhaHash, String perfil) {
        String sql = "INSERT INTO administradores (nome, usuario, senha_hash, perfil) VALUES (?, ?, ?, ?)";

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, nome);
            stmt.setString(2, usuario);
            stmt.setString(3, senhaHash);
            stmt.setString(4, perfil);
            stmt.executeUpdate();

            try (ResultSet chaves = stmt.getGeneratedKeys()) {
                chaves.next();
                long idGerado = chaves.getLong(1);
                return buscarPorId(idGerado)
                        .orElseThrow(() -> new IllegalStateException(
                                "Administrador recém-criado não encontrado (id=" + idGerado + ")."));
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new RegistroDuplicadoException("Já existe um administrador cadastrado com esse usuário.");
            }
            throw new IllegalStateException("Erro ao criar administrador.", e);
        }
    }

    public Administrador criar(String nome, String usuario, String senhaHash) {
        return criar(nome, usuario, senhaHash, "COMUM");
    }

    public boolean existeAdminCadastrado() {
        String sql = "SELECT 1 FROM administradores WHERE perfil = 'ADMIN' LIMIT 1";
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao verificar existência de admin.", e);
        }
    }

    /**
     * Atualiza o perfil de um administrador (usado para promover um usuário
     * COMUM a administrador master — ver {@code AdministradorService#promoverParaAdmin}).
     */
    public boolean atualizarPerfil(long id, String perfil) {
        String sql = "UPDATE administradores SET perfil = ? WHERE id = ?";
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {

            stmt.setString(1, perfil);
            stmt.setLong(2, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao atualizar perfil do administrador.", e);
        }
    }

    public boolean remover(long id) {
        String sql = "DELETE FROM administradores WHERE id = ? AND perfil != 'ADMIN'";
        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql)) {
            stmt.setLong(1, id);
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao remover usuário do sistema.", e);
        }
    }

    /** Lista todos os administradores cadastrados, mais recente primeiro. */
    public List<Administrador> listarTodos() {
        String sql = """
                SELECT id, nome, usuario, senha_hash, perfil, criado_em
                FROM administradores
                ORDER BY criado_em DESC
                """;

        try (Connection conexao = DataSourceProvider.getConnection();
             PreparedStatement stmt = conexao.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            List<Administrador> resultado = new ArrayList<>();
            while (rs.next()) {
                resultado.add(mapearLinha(rs));
            }
            return resultado;
        } catch (SQLException e) {
            throw new IllegalStateException("Erro ao listar administradores.", e);
        }
    }

    private Administrador mapearLinha(ResultSet rs) throws SQLException {
        Administrador administrador = new Administrador();
        administrador.setId(rs.getLong("id"));
        administrador.setNome(rs.getString("nome"));
        administrador.setUsuario(rs.getString("usuario"));
        administrador.setSenhaHash(rs.getString("senha_hash"));
        administrador.setPerfil(rs.getString("perfil"));
        administrador.setCriadoEm(rs.getObject("criado_em", OffsetDateTime.class));
        return administrador;
    }
}
