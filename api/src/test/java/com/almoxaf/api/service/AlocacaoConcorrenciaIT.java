package com.almoxaf.api.service;

import com.almoxaf.api.config.DataSourceProvider;
import com.almoxaf.api.dto.AlocacaoResultadoDTO;
import com.almoxaf.api.exception.RegraDeNegocioException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Teste de integração: duas entregas simultâneas do MESMO item para pessoas
 * diferentes. Só o índice único parcial {@code idx_alocacao_ativa_unica} do
 * PostgreSQL impede a dupla alocação; este teste valida que a violação
 * (SQLState 23505) é traduzida em {@link RegraDeNegocioException}
 * ("já está com ...") e que sobra uma única alocação ativa.
 *
 * <p><b>Precisa de um PostgreSQL real e DESCARTÁVEL</b> (nunca um banco com
 * dados reais ou compartilhado), com o schema {@code db/init/001_schema.sql}
 * aplicado. O teste cria os próprios dados (com sufixo único) e os remove ao
 * final, mas por segurança só roda com opt-in explícito e se o nome do banco
 * em {@code DB_URL} terminar em {@code _it} ou {@code _test}. Não faz parte do
 * {@code mvn test} padrão: o Surefire não seleciona classes {@code *IT}.</p>
 *
 * <p>Como executar (a partir de {@code almoxaf-project/}; senha vem do
 * ambiente, nunca do código):</p>
 * <pre>{@code
 * export DB_PASSWORD=<SENHA_DO_BANCO_DESCARTAVEL>
 *
 * docker run -d --name almoxaf-it-db -p 55432:5432 \
 *   -e POSTGRES_USER=almoxaf_it -e POSTGRES_PASSWORD="$DB_PASSWORD" -e POSTGRES_DB=almoxaf_it \
 *   -v "$PWD/db/init/001_schema.sql:/docker-entrypoint-initdb.d/001_schema.sql:ro" \
 *   postgres:15
 *
 * export ALMOXAF_IT_DB=true
 * export DB_URL=jdbc:postgresql://localhost:55432/almoxaf_it
 * export DB_USER=almoxaf_it
 * cd api && mvn -Dtest=AlocacaoConcorrenciaIT test
 *
 * docker rm -f almoxaf-it-db
 * }</pre>
 */
@EnabledIfEnvironmentVariable(named = "ALMOXAF_IT_DB", matches = "true")
class AlocacaoConcorrenciaIT {

    private long adminId;
    private long usuarioAId;
    private long usuarioBId;
    private long equipamentoId;
    private String codigo;
    private String nomeA;
    private String nomeB;

    @BeforeAll
    static void abrirPool() {
        // O IT nunca deve cair nos valores padrão de application.properties.
        for (String variavel : new String[] {"DB_URL", "DB_USER", "DB_PASSWORD"}) {
            String valor = System.getenv(variavel);
            assumeTrue(valor != null && !valor.isBlank(),
                    "defina " + variavel + " apontando para um PostgreSQL descartável");
        }
        // Guarda extra: o IT cria e apaga linhas, então só roda em banco cujo nome termine em _it ou _test.
        String banco = nomeDoBanco(System.getenv("DB_URL"));
        assumeTrue(banco.endsWith("_it") || banco.endsWith("_test"),
                "DB_URL deve apontar para um banco descartável cujo nome termine em _it ou _test "
                        + "(encontrado: '" + banco + "'); o teste não será executado");
        DataSourceProvider.init();
    }

    /** Nome do banco em {@code jdbc:postgresql://host:porta/banco?params}; vazio se não der para extrair. */
    static String nomeDoBanco(String url) {
        if (url == null) return "";
        String semParametros = url.split("[?;]", 2)[0];
        String semBarraFinal = semParametros.endsWith("/")
                ? semParametros.substring(0, semParametros.length() - 1)
                : semParametros;
        int barra = semBarraFinal.lastIndexOf('/');
        // Precisa haver um '/' depois de "//host": senão não há nome de banco na URL.
        if (barra < 0 || semBarraFinal.charAt(Math.max(0, barra - 1)) == '/') return "";
        return semBarraFinal.substring(barra + 1).toLowerCase();
    }

    @AfterAll
    static void fecharPool() {
        DataSourceProvider.close();
    }

    @BeforeEach
    void criarCenario() throws SQLException {
        // Sufixo único por repetição: nada colide com dados existentes.
        String sufixo = Long.toString(System.nanoTime());
        String base = sufixo.substring(Math.max(0, sufixo.length() - 9));
        codigo = "IT-CONC-" + sufixo;
        nomeA = "Pessoa A " + base;
        nomeB = "Pessoa B " + base;

        try (Connection c = DataSourceProvider.getConnection()) {
            adminId = inserir(c,
                    "INSERT INTO administradores (nome, usuario, senha_hash, perfil) "
                            + "VALUES (?, ?, ?, 'COMUM') RETURNING id",
                    "Admin IT " + base, "it-" + sufixo, "hash-de-teste-nao-utilizavel");
            usuarioAId = inserir(c,
                    "INSERT INTO usuarios (nome, identificador) VALUES (?, ?) RETURNING id", nomeA, identificador(base, 'a'));
            usuarioBId = inserir(c,
                    "INSERT INTO usuarios (nome, identificador) VALUES (?, ?) RETURNING id", nomeB, identificador(base, 'b'));
            equipamentoId = inserir(c,
                    "INSERT INTO equipamentos (nome, codigo, tipo) VALUES (?, ?, 'equipamento') RETURNING id",
                    "Notebook IT " + base, codigo);
        }
    }

    @AfterEach
    void limparCenario() throws SQLException {
        // Os ids só são não-zero para o que o @BeforeEach chegou a criar; limpa apenas isso,
        // mesmo que ele tenha falhado no meio. Cada remoção é independente das demais.
        SQLException falha = null;
        try (Connection c = DataSourceProvider.getConnection()) {
            // admin -> cascata na auditoria; equipamento -> cascata nas alocações; depois as pessoas.
            falha = remover(c, falha, "DELETE FROM administradores WHERE id = ?", adminId);
            falha = remover(c, falha, "DELETE FROM equipamentos WHERE id = ?", equipamentoId);
            falha = remover(c, falha, "DELETE FROM usuarios WHERE id = ?", usuarioAId);
            falha = remover(c, falha, "DELETE FROM usuarios WHERE id = ?", usuarioBId);
        }
        if (falha != null) throw falha;
    }

    private static SQLException remover(Connection c, SQLException falhaAnterior, String sql, long id) {
        if (id == 0) return falhaAnterior;
        try {
            executar(c, sql, id);
            return falhaAnterior;
        } catch (SQLException e) {
            if (falhaAnterior == null) return e;
            falhaAnterior.addSuppressed(e);
            return falhaAnterior;
        }
    }

    @RepeatedTest(20)
    void duasEntregasSimultaneas_apenasUmaPassa() throws Exception {
        AlocacaoService service = new AlocacaoService();
        CountDownLatch prontas = new CountDownLatch(2);
        CountDownLatch largada = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<AlocacaoResultadoDTO> paraA = pool.submit(entrega(service, usuarioAId, prontas, largada));
            Future<AlocacaoResultadoDTO> paraB = pool.submit(entrega(service, usuarioBId, prontas, largada));

            assertTrue(prontas.await(10, TimeUnit.SECONDS), "as threads não ficaram prontas a tempo");
            largada.countDown();

            List<AlocacaoResultadoDTO> sucessos = new ArrayList<>();
            List<Throwable> falhas = new ArrayList<>();
            coletar(paraA, sucessos, falhas);
            coletar(paraB, sucessos, falhas);

            assertEquals(1, sucessos.size(), "exatamente uma entrega deve concluir");
            assertEquals(1, falhas.size(), "exatamente uma entrega deve falhar");

            // A perdedora tem de receber o erro de negócio (422), não violação crua nem erro genérico.
            RegraDeNegocioException erro = assertInstanceOf(RegraDeNegocioException.class, falhas.get(0));
            assertTrue(erro.getMessage().startsWith("já está com "), "mensagem inesperada: " + erro.getMessage());
            assertEquals("já está com " + sucessos.get(0).usuarioNome(), erro.getMessage(),
                    "a mensagem deve citar quem ficou com o item");
        } finally {
            pool.shutdownNow();
        }

        // Uma só linha ativa para o item e uma só auditoria de entrega.
        try (Connection c = DataSourceProvider.getConnection()) {
            assertEquals(1L, contar(c,
                    "SELECT count(*) FROM alocacoes WHERE equipamento_id = ? AND data_fim IS NULL", equipamentoId));
            assertEquals(1L, contar(c,
                    "SELECT count(*) FROM acoes_auditoria WHERE equipamento_id = ? AND tipo_acao = 'ENTREGA'",
                    equipamentoId));
        }
    }

    private Callable<AlocacaoResultadoDTO> entrega(AlocacaoService service, long usuarioId,
                                                   CountDownLatch prontas, CountDownLatch largada) {
        return () -> {
            prontas.countDown();
            largada.await();
            return service.entregar(codigo, usuarioId, adminId);
        };
    }

    private static void coletar(Future<AlocacaoResultadoDTO> futuro, List<AlocacaoResultadoDTO> sucessos,
                                List<Throwable> falhas) throws InterruptedException {
        try {
            sucessos.add(futuro.get(30, TimeUnit.SECONDS));
        } catch (ExecutionException e) {
            falhas.add(e.getCause());
        } catch (java.util.concurrent.TimeoutException e) {
            throw new AssertionError("a entrega não terminou em 30s (possível deadlock)", e);
        }
    }

    /** Identificador sintético no formato do schema (só letras minúsculas separadas por ponto). */
    private static String identificador(String base, char marca) {
        StringBuilder letras = new StringBuilder();
        for (char d : base.toCharArray()) letras.append((char) ('a' + (d - '0')));
        return "it." + letras + marca;
    }

    private static long inserir(Connection c, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            vincular(stmt, parametros);
            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void executar(Connection c, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            vincular(stmt, parametros);
            stmt.executeUpdate();
        }
    }

    private static long contar(Connection c, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement stmt = c.prepareStatement(sql)) {
            vincular(stmt, parametros);
            try (ResultSet rs = stmt.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private static void vincular(PreparedStatement stmt, Object[] parametros) throws SQLException {
        for (int i = 0; i < parametros.length; i++) {
            stmt.setObject(i + 1, parametros[i]);
        }
    }
}
