package com.almoxaf.api.migration;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.service.GeradorIdentificador;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Migração única: substitui usuarios.cpf por usuarios.identificador.
 * Aplica tudo numa única transação; havendo conflito ou nome inválido,
 * imprime a lista e faz rollback. Idempotente (se cpf não existe, encerra).
 */
public final class MigracaoIdentificadores {

    static final int TAMANHO_MAXIMO = 100;

    /** Remove a chave cpf de snapshots JSON antigos do histórico de auditoria. */
    static final List<String> SCRUB_AUDITORIA = List.of(
            "UPDATE acoes_auditoria SET dados_anteriores = dados_anteriores - 'cpf' "
                    + "WHERE dados_anteriores IS NOT NULL AND jsonb_typeof(dados_anteriores) = 'object'",
            "UPDATE acoes_auditoria SET dados_novos = dados_novos - 'cpf' "
                    + "WHERE dados_novos IS NOT NULL AND jsonb_typeof(dados_novos) = 'object'");

    static final List<String> REMOCAO_CPF = List.of(
            "ALTER TABLE usuarios DROP CONSTRAINT IF EXISTS chk_cpf_formato",
            "ALTER TABLE usuarios DROP COLUMN cpf");

    /** Comandos finais, na ordem: o scrub do histórico precede o DROP da coluna cpf. */
    static List<String> comandosFinais() {
        List<String> lista = new ArrayList<>(SCRUB_AUDITORIA);
        lista.addAll(REMOCAO_CPF);
        return Collections.unmodifiableList(lista);
    }

    public record UsuarioNome(long id, String nome) {
    }

    public record PlanoMigracao(Map<Long, String> mapeamento,
                                Map<String, List<Long>> conflitos,
                                List<Long> invalidos,
                                Map<Long, String> longos) {
        public boolean aplicavel() {
            return conflitos.isEmpty() && invalidos.isEmpty() && longos.isEmpty();
        }
    }

    private MigracaoIdentificadores() {
    }

    /** Puro: calcula identificadores, conflitos e nomes inválidos. */
    public static PlanoMigracao planejar(List<UsuarioNome> usuarios) {
        Map<String, List<Long>> porIdentificador = new LinkedHashMap<>();
        List<Long> invalidos = new ArrayList<>();
        Map<Long, String> longos = new LinkedHashMap<>();
        for (UsuarioNome u : usuarios) {
            Optional<String> ident = GeradorIdentificador.gerar(u.nome());
            if (ident.isEmpty()) {
                invalidos.add(u.id());
            } else if (ident.get().length() > TAMANHO_MAXIMO) {
                longos.put(u.id(), ident.get());
            } else {
                porIdentificador.computeIfAbsent(ident.get(), k -> new ArrayList<>()).add(u.id());
            }
        }
        Map<String, List<Long>> conflitos = new LinkedHashMap<>();
        Map<Long, String> mapeamento = new LinkedHashMap<>();
        porIdentificador.forEach((ident, ids) -> {
            if (ids.size() > 1) {
                conflitos.put(ident, ids);
            } else {
                mapeamento.put(ids.get(0), ident);
            }
        });
        if (!conflitos.isEmpty() || !invalidos.isEmpty() || !longos.isEmpty()) {
            mapeamento.clear();
        }
        return new PlanoMigracao(mapeamento, conflitos, Collections.unmodifiableList(invalidos), longos);
    }

    public static void main(String[] args) throws SQLException {
        boolean abortada = false;
        DataSourceProvider.init();
        try (Connection con = DataSourceProvider.getConnection()) {
            con.setAutoCommit(false);
            try {
                if (!temColunaCpf(con)) {
                    System.out.println("Coluna cpf não existe; migração já aplicada.");
                    con.rollback();
                    return;
                }
                try (Statement st = con.createStatement()) {
                    st.execute("ALTER TABLE usuarios ADD COLUMN identificador VARCHAR(100)");
                }
                PlanoMigracao plano = planejar(lerUsuarios(con));
                if (!plano.aplicavel()) {
                    System.out.println("Migração abortada (rollback). Resolva antes de reexecutar.");
                    plano.conflitos().forEach((i, ids) ->
                            System.out.println("Conflito '" + i + "': usuarios ids " + ids));
                    plano.invalidos().forEach(id ->
                            System.out.println("Nome inválido (sem sobrenome): usuario id " + id));
                    plano.longos().forEach((id, i) ->
                            System.out.println("Identificador excede " + TAMANHO_MAXIMO
                                    + " caracteres: usuario id " + id));
                    con.rollback();
                    abortada = true;
                    return;
                }
                try (Statement st = con.createStatement()) {
                    for (String sql : SCRUB_AUDITORIA) {
                        st.execute(sql);
                    }
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE usuarios SET identificador = ? WHERE id = ?")) {
                    for (Map.Entry<Long, String> e : plano.mapeamento().entrySet()) {
                        ps.setString(1, e.getValue());
                        ps.setLong(2, e.getKey());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                try (Statement st = con.createStatement()) {
                    st.execute("ALTER TABLE usuarios ALTER COLUMN identificador SET NOT NULL");
                    st.execute("ALTER TABLE usuarios ADD CONSTRAINT uq_usuarios_identificador UNIQUE (identificador)");
                    st.execute("ALTER TABLE usuarios ADD CONSTRAINT chk_identificador_formato "
                            + "CHECK (identificador ~ '^[a-z]+(\\.[a-z]+)+$')");
                    for (String sql : REMOCAO_CPF) {
                        st.execute(sql);
                    }
                }
                con.commit();
                System.out.println("Migração concluída: " + plano.mapeamento().size() + " usuários.");
            } catch (SQLException | RuntimeException ex) {
                con.rollback();
                throw ex;
            }
        } finally {
            DataSourceProvider.close();
            if (abortada) {
                System.exit(1);
            }
        }
    }

    private static boolean temColunaCpf(Connection con) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT 1 FROM information_schema.columns "
                        + "WHERE table_name = 'usuarios' AND column_name = 'cpf' AND table_schema = current_schema()");
             ResultSet rs = ps.executeQuery()) {
            return rs.next();
        }
    }

    private static List<UsuarioNome> lerUsuarios(Connection con) throws SQLException {
        List<UsuarioNome> lista = new ArrayList<>();
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, nome FROM usuarios ORDER BY id")) {
            while (rs.next()) {
                lista.add(new UsuarioNome(rs.getLong("id"), rs.getString("nome")));
            }
        }
        return lista;
    }
}
