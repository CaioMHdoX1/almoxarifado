package com.almoxaf.api.service;

import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.AcaoAuditoria;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.AuditoriaRepository;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditoriaServiceTest {

    private AuditoriaRepository auditoriaRepository;
    private AuditoriaService service;
    private Connection conexao;

    @BeforeEach
    void montar() {
        auditoriaRepository = mock(AuditoriaRepository.class);
        service = new AuditoriaService(auditoriaRepository, mock(EquipamentoRepository.class));
        conexao = mock(Connection.class);
    }

    @Test
    void registrarEntrega_gravaTipoEntregaEJsonSomenteComIds() throws Exception {
        service.registrarEntrega(conexao, 7L, "Admin", 10L, "Notebook", "PAT-1", 3L, "Fulano", 55L);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> descricao = ArgumentCaptor.forClass(String.class);
        verify(auditoriaRepository).registrarNaTransacao(eq(conexao), eq(7L), eq("Admin"), eq("ENTREGA"),
                eq(10L), descricao.capture(), eq(null), json.capture());

        JsonNode no = new ObjectMapper().readTree(json.getValue());
        assertEquals(55L, no.get("alocacaoId").asLong());
        assertEquals(3L, no.get("usuarioId").asLong());
        assertEquals(10L, no.get("equipamentoId").asLong());
        assertEquals(3, no.size());
        assertTrue(descricao.getValue().startsWith("Entregou 'Notebook' (código: PAT-1) para Fulano"));
    }

    @Test
    void registrarDevolucao_gravaTipoDevolucao() throws SQLException {
        service.registrarDevolucao(conexao, 7L, "Admin", 10L, "Notebook", "PAT-1", 3L, "Fulano", 55L);

        ArgumentCaptor<String> descricao = ArgumentCaptor.forClass(String.class);
        verify(auditoriaRepository).registrarNaTransacao(eq(conexao), eq(7L), eq("Admin"), eq("DEVOLUCAO"),
                eq(10L), descricao.capture(), eq(null), any());
        assertTrue(descricao.getValue().startsWith("Recebeu a devolução de 'Notebook' (código: PAT-1) de Fulano"));
    }

    @Test
    void desfazer_entregaEDevolucao_sempreRecusado() {
        for (String tipo : new String[]{"ENTREGA", "DEVOLUCAO"}) {
            AcaoAuditoria acao = new AcaoAuditoria();
            acao.setTipoAcao(tipo);
            when(auditoriaRepository.buscarPorId(1L)).thenReturn(Optional.of(acao));

            RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class, () -> service.desfazer(1L));
            assertTrue(e.getMessage().contains("não podem ser desfeitas"));
        }
    }

    @Test
    void remocaoDeUsuarioNaoGravaCpfNoSnapshot() {
        AuditoriaRepository repo = mock(AuditoriaRepository.class);
        AuditoriaService service = new AuditoriaService(repo, mock(EquipamentoRepository.class));
        Usuario removido = new Usuario(1L, "Ana Costa", "ana.costa", "Projeto Orion", OffsetDateTime.now());

        service.registrarRemocaoUsuario(9L, "admin", removido);

        ArgumentCaptor<String> anterior = ArgumentCaptor.forClass(String.class);
        verify(repo).registrar(anyLong(), any(), eq("REMOCAO_USUARIO"), any(), any(), anterior.capture(), any());
        assertTrue(anterior.getValue().contains("ana.costa"));
        assertFalse(anterior.getValue().toLowerCase().contains("cpf"));
    }
}
