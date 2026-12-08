package com.almoxaf.api.migration;

import com.almoxaf.api.migration.MigracaoIdentificadores.PlanoMigracao;
import com.almoxaf.api.migration.MigracaoIdentificadores.UsuarioNome;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MigracaoIdentificadoresTest {

    @Test
    void conflitoEntreNomesQueGeramMesmoIdentificador() {
        PlanoMigracao plano = MigracaoIdentificadores.planejar(List.of(
                new UsuarioNome(1, "João Silva"),
                new UsuarioNome(2, "Joao da Silva"),
                new UsuarioNome(3, "Ana Costa")));

        assertEquals(Map.of("joao.silva", List.of(1L, 2L)), plano.conflitos());
        assertTrue(plano.mapeamento().isEmpty());
        assertFalse(plano.aplicavel());
    }

    @Test
    void semConflitoMapeiaTodos() {
        PlanoMigracao plano = MigracaoIdentificadores.planejar(List.of(
                new UsuarioNome(1, "João Silva"),
                new UsuarioNome(3, "Ana Costa")));

        assertEquals(Map.of(1L, "joao.silva", 3L, "ana.costa"), plano.mapeamento());
        assertTrue(plano.conflitos().isEmpty());
        assertTrue(plano.invalidos().isEmpty());
        assertTrue(plano.aplicavel());
    }

    @Test
    void nomeSemSobrenomeEInvalido() {
        PlanoMigracao plano = MigracaoIdentificadores.planejar(List.of(
                new UsuarioNome(1, "Madonna"),
                new UsuarioNome(2, "Ana Costa")));

        assertEquals(List.of(1L), plano.invalidos());
        assertFalse(plano.aplicavel());
    }

    @Test
    void identificadorAcimaDe100CaracteresAbortaOPlano() {
        String longo = "a".repeat(60) + " " + "b".repeat(60);
        PlanoMigracao plano = MigracaoIdentificadores.planejar(List.of(
                new UsuarioNome(1, longo),
                new UsuarioNome(2, "Ana Costa")));

        assertEquals(Set.of(1L), plano.longos().keySet());
        assertTrue(plano.mapeamento().isEmpty());
        assertFalse(plano.aplicavel());
    }

    @Test
    void identificadorDeExatos100CaracteresEAceito() {
        String nome = "a".repeat(49) + " " + "b".repeat(50);
        PlanoMigracao plano = MigracaoIdentificadores.planejar(List.of(new UsuarioNome(1, nome)));

        assertTrue(plano.longos().isEmpty());
        assertTrue(plano.aplicavel());
    }

    @Test
    void conflitoEInvalidoJuntosNaoSaoAplicaveis() {
        PlanoMigracao plano = MigracaoIdentificadores.planejar(List.of(
                new UsuarioNome(1, "João Silva"),
                new UsuarioNome(2, "Joao da Silva"),
                new UsuarioNome(3, "Madonna")));

        assertFalse(plano.conflitos().isEmpty());
        assertEquals(List.of(3L), plano.invalidos());
        assertFalse(plano.aplicavel());
    }

    @Test
    void scrubDoHistoricoDeAuditoriaPrecedeODropDaColunaCpf() {
        List<String> comandos = MigracaoIdentificadores.comandosFinais();
        int dropCpf = -1;
        int scrubAnteriores = -1;
        int scrubNovos = -1;
        for (int i = 0; i < comandos.size(); i++) {
            String c = comandos.get(i);
            if (c.contains("DROP COLUMN cpf")) dropCpf = i;
            if (c.contains("SET dados_anteriores = dados_anteriores - 'cpf'")) scrubAnteriores = i;
            if (c.contains("SET dados_novos = dados_novos - 'cpf'")) scrubNovos = i;
        }
        assertTrue(scrubAnteriores >= 0 && scrubNovos >= 0 && dropCpf >= 0);
        assertTrue(scrubAnteriores < dropCpf);
        assertTrue(scrubNovos < dropCpf);
    }

    @Test
    void scrubIgnoraNulosEValoresQueNaoSaoObjetoJson() {
        for (String sql : MigracaoIdentificadores.SCRUB_AUDITORIA) {
            assertTrue(sql.contains("IS NOT NULL"));
            assertTrue(sql.contains("jsonb_typeof"));
        }
    }
}
