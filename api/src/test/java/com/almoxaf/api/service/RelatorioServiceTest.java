package com.almoxaf.api.service;

import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.Movimentacao;
import com.almoxaf.api.model.Relatorio;
import com.almoxaf.api.repository.AlocacaoRepository;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.repository.RelatorioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RelatorioServiceTest {

    private AlocacaoRepository alocacaoRepository;
    private EquipamentoRepository equipamentoRepository;
    private RelatorioRepository relatorioRepository;
    private RelatorioService relatorioService;

    @BeforeEach
    void montarDependencias() {
        alocacaoRepository = mock(AlocacaoRepository.class);
        equipamentoRepository = mock(EquipamentoRepository.class);
        relatorioRepository = mock(RelatorioRepository.class);
        relatorioService = new RelatorioService(alocacaoRepository, equipamentoRepository, relatorioRepository);
    }

    @Test
    void deveRejeitarPeriodoComFimAntesDoInicio() {
        OffsetDateTime agora = OffsetDateTime.now();
        assertThrows(RegraDeNegocioException.class,
                () -> relatorioService.gerar(agora, agora.minusDays(1)));
    }

    @Test
    void deveGerarRelatorioContandoEntregasEDevolucoes() {
        OffsetDateTime inicio = OffsetDateTime.now().minusDays(15);
        OffsetDateTime fim = OffsetDateTime.now();

        when(alocacaoRepository.listarEntregasNoPeriodo(inicio, fim)).thenReturn(List.of(
                new Movimentacao("Notebook", "PAT-001", "Ana", "ana.costa", fim),
                new Movimentacao("Monitor", "PAT-002", "Carlos", "carlos.souza", fim)
        ));
        when(alocacaoRepository.listarDevolucoesNoPeriodo(inicio, fim)).thenReturn(List.of(
                new Movimentacao("Teclado", "PAT-003", "Marina", "marina.lima", fim)
        ));
        when(equipamentoRepository.listarTodosComStatus()).thenReturn(List.of());

        Relatorio salvo = new Relatorio();
        salvo.setId(1L);
        salvo.setPeriodoInicio(inicio);
        salvo.setPeriodoFim(fim);
        salvo.setGeradoEm(OffsetDateTime.now());
        salvo.setTotalEntregas(2);
        salvo.setTotalDevolucoes(1);
        when(relatorioRepository.salvar(eq(inicio), eq(fim), eq(2), eq(1), anyString())).thenReturn(salvo);

        var resultado = relatorioService.gerar(inicio, fim);

        assertEquals(2, resultado.getTotalEntregas());
        assertEquals(1, resultado.getTotalDevolucoes());
        assertEquals("ana.costa", new Movimentacao("N", "P", "Ana", "ana.costa", fim).getUsuarioIdentificador());
    }

    @Test
    void devePrecisarGerarQuandoNuncaGerouAntes() {
        when(relatorioRepository.buscarDataDoUltimoGerado()).thenReturn(Optional.empty());

        assertTrue(relatorioService.devePrecisarGerarAutomatico());
    }

    @Test
    void naoDevePrecisarGerarSeUltimoFoiHaMenosDe15Dias() {
        when(relatorioRepository.buscarDataDoUltimoGerado())
                .thenReturn(Optional.of(OffsetDateTime.now().minusDays(5)));

        assertFalse(relatorioService.devePrecisarGerarAutomatico());
    }

    @Test
    void devePrecisarGerarSeUltimoFoiHaMaisDe15Dias() {
        when(relatorioRepository.buscarDataDoUltimoGerado())
                .thenReturn(Optional.of(OffsetDateTime.now().minusDays(16)));

        assertTrue(relatorioService.devePrecisarGerarAutomatico());
    }
}
