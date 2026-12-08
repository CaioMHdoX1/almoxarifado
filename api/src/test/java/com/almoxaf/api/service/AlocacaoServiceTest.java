package com.almoxaf.api.service;

import com.almoxaf.api.dto.AlocacaoResultadoDTO;
import com.almoxaf.api.exception.RecursoNaoEncontradoException;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.Administrador;
import com.almoxaf.api.model.Equipamento;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.AdministradorRepository;
import com.almoxaf.api.repository.AlocacaoRepository;
import com.almoxaf.api.repository.AlocacaoRepository.AlocacaoAtiva;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlocacaoServiceTest {

    private static final long ADMIN_ID = 7L;

    private EquipamentoRepository equipamentoRepository;
    private UsuarioRepository usuarioRepository;
    private AlocacaoRepository alocacaoRepository;
    private AdministradorRepository administradorRepository;
    private AuditoriaService auditoriaService;
    private Connection conexao;
    private AlocacaoService service;

    @BeforeEach
    void montarDependencias() {
        equipamentoRepository = mock(EquipamentoRepository.class);
        usuarioRepository = mock(UsuarioRepository.class);
        alocacaoRepository = mock(AlocacaoRepository.class);
        administradorRepository = mock(AdministradorRepository.class);
        auditoriaService = mock(AuditoriaService.class);
        conexao = mock(Connection.class);
        service = new AlocacaoService(equipamentoRepository, usuarioRepository, alocacaoRepository,
                administradorRepository, auditoriaService, () -> conexao);

        Administrador admin = new Administrador();
        admin.setNome("Admin Teste");
        when(administradorRepository.buscarPorId(ADMIN_ID)).thenReturn(Optional.of(admin));
    }

    private Equipamento equipamento(String tipo) {
        Equipamento e = new Equipamento();
        e.setId(10L);
        e.setNome("Notebook");
        e.setCodigo("PAT-1");
        e.setTipo(tipo);
        return e;
    }

    private void itemExiste(String tipo) {
        when(equipamentoRepository.buscarPorCodigo("PAT-1")).thenReturn(Optional.of(equipamento(tipo)));
    }

    private void usuarioExiste() {
        when(usuarioRepository.buscarPorId(3L))
                .thenReturn(Optional.of(new Usuario(3L, "Fulano", "fulano.silva", "Proj", null)));
    }

    private void usuarioExisteNaConexao() throws SQLException {
        when(usuarioRepository.buscarPorId(conexao, 3L))
                .thenReturn(Optional.of(new Usuario(3L, "Fulano", "fulano.silva", "Proj", null)));
    }

    @Test
    void entregar_itemDisponivel_criaAlocacaoERegistraAuditoria() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L)).thenReturn(Optional.empty());
        when(alocacaoRepository.criar(conexao, 10L, 3L, ADMIN_ID)).thenReturn(55L);

        AlocacaoResultadoDTO r = service.entregar("PAT-1", 3L, ADMIN_ID);

        assertEquals("Notebook", r.equipamentoNome());
        assertEquals("PAT-1", r.equipamentoCodigo());
        assertEquals("Fulano", r.usuarioNome());
        assertEquals("fulano.silva", r.usuarioIdentificador());
        verify(alocacaoRepository, times(1)).criar(conexao, 10L, 3L, ADMIN_ID);
        verify(auditoriaService).registrarEntrega(eq(conexao), eq(ADMIN_ID), eq("Admin Teste"),
                eq(10L), eq("Notebook"), eq("PAT-1"), eq(3L), eq("Fulano"), eq(55L));
        verify(conexao).commit();
        verify(conexao, never()).rollback();
    }

    @Test
    void entregar_itemJaAlocado_lanca422ComNomeDeQuemEstaComItem() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L))
                .thenReturn(Optional.of(new AlocacaoAtiva(1L, 9L, "Fulano")));

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class,
                () -> service.entregar("PAT-1", 3L, ADMIN_ID));

        assertEquals("já está com Fulano", e.getMessage());
        verify(alocacaoRepository, never()).criar(any(), anyLong(), anyLong(), anyLong());
        verify(conexao, never()).commit();
    }

    @Test
    void entregar_itemDeAlmoxarifado_lancaRegraDeNegocio() throws SQLException {
        itemExiste("almoxarifado");
        usuarioExiste();

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class,
                () -> service.entregar("PAT-1", 3L, ADMIN_ID));

        assertEquals("item controlado por quantidade, não pode ser alocado", e.getMessage());
        verify(alocacaoRepository, never()).buscarAtivaPorEquipamento(any(), anyLong());
        verify(alocacaoRepository, never()).criar(any(), anyLong(), anyLong(), anyLong());
    }

    @Test
    void entregar_codigoInexistente_lancaNaoEncontrado() {
        when(equipamentoRepository.buscarPorCodigo(anyString())).thenReturn(Optional.empty());

        RecursoNaoEncontradoException e = assertThrows(RecursoNaoEncontradoException.class,
                () -> service.entregar("XXX", 3L, ADMIN_ID));

        assertEquals("equipamento não encontrado", e.getMessage());
    }

    @Test
    void entregar_usuarioInexistente_lancaNaoEncontrado() {
        itemExiste("equipamento");
        when(usuarioRepository.buscarPorId(3L)).thenReturn(Optional.empty());

        RecursoNaoEncontradoException e = assertThrows(RecursoNaoEncontradoException.class,
                () -> service.entregar("PAT-1", 3L, ADMIN_ID));

        assertEquals("usuário não encontrado", e.getMessage());
    }

    @Test
    void entregar_codigoComEspacos_eTratadoAposTrim() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L)).thenReturn(Optional.empty());
        when(alocacaoRepository.criar(conexao, 10L, 3L, ADMIN_ID)).thenReturn(1L);

        AlocacaoResultadoDTO r = service.entregar("  PAT-1 ", 3L, ADMIN_ID);

        assertEquals("PAT-1", r.equipamentoCodigo());
        verify(equipamentoRepository).buscarPorCodigo("PAT-1");
    }

    @Test
    void entregar_violacaoDeUnicidade_traduzPara422ComNome() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new AlocacaoAtiva(2L, 9L, "Beltrano")));
        when(alocacaoRepository.criar(conexao, 10L, 3L, ADMIN_ID))
                .thenThrow(new SQLException("duplicado", "23505"));

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class,
                () -> service.entregar("PAT-1", 3L, ADMIN_ID));

        assertEquals("já está com Beltrano", e.getMessage());
        verify(conexao).rollback();
        verify(conexao, never()).commit();
        // No PostgreSQL real, ler numa transação abortada falha (25P02): o rollback
        // precisa vir antes da leitura do nome de quem está com o item.
        org.mockito.InOrder ordem = org.mockito.Mockito.inOrder(alocacaoRepository, conexao);
        ordem.verify(alocacaoRepository).criar(conexao, 10L, 3L, ADMIN_ID);
        ordem.verify(conexao).rollback();
        ordem.verify(alocacaoRepository).buscarAtivaPorEquipamento(conexao, 10L);
    }

    @Test
    void entregar_falhaDeBanco_fazRollbackELancaErroGenerico() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L)).thenReturn(Optional.empty());
        when(alocacaoRepository.criar(conexao, 10L, 3L, ADMIN_ID))
                .thenThrow(new SQLException("detalhe interno", "08006"));

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.entregar("PAT-1", 3L, ADMIN_ID));

        assertFalse(e.getMessage().contains("detalhe interno"));
        verify(conexao).rollback();
        verify(conexao, never()).commit();
    }

    @Test
    void devolver_comAlocacaoAtiva_encerraERegistraAuditoria() throws SQLException {
        itemExiste("equipamento");
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L))
                .thenReturn(Optional.of(new AlocacaoAtiva(42L, 3L, "Fulano")));
        when(alocacaoRepository.encerrar(conexao, 42L)).thenReturn(true);
        usuarioExisteNaConexao();

        AlocacaoResultadoDTO r = service.devolver("PAT-1", ADMIN_ID);

        assertEquals("Fulano", r.usuarioNome());
        verify(usuarioRepository, never()).buscarPorId(anyLong());
        verify(alocacaoRepository).encerrar(conexao, 42L);
        verify(auditoriaService).registrarDevolucao(eq(conexao), eq(ADMIN_ID), eq("Admin Teste"),
                eq(10L), eq("Notebook"), eq("PAT-1"), eq(3L), eq("Fulano"), eq(42L));
        verify(conexao).commit();
    }

    @Test
    void devolver_semAlocacaoAtiva_lancaRegraDeNegocio() throws SQLException {
        itemExiste("equipamento");
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L)).thenReturn(Optional.empty());

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class,
                () -> service.devolver("PAT-1", ADMIN_ID));

        assertEquals("item não está alocado", e.getMessage());
        verify(alocacaoRepository, never()).encerrar(any(), anyLong());
    }

    @Test
    void devolver_duasVezes_segundaFalha() throws SQLException {
        itemExiste("equipamento");
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L))
                .thenReturn(Optional.of(new AlocacaoAtiva(42L, 3L, "Fulano")))
                .thenReturn(Optional.empty());
        when(alocacaoRepository.encerrar(conexao, 42L)).thenReturn(true);
        usuarioExisteNaConexao();

        service.devolver("PAT-1", ADMIN_ID);
        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class,
                () -> service.devolver("PAT-1", ADMIN_ID));

        assertEquals("item não está alocado", e.getMessage());
    }

    @Test
    void devolver_encerrarSemLinhasAfetadas_lancaRegraDeNegocio() throws SQLException {
        itemExiste("equipamento");
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L))
                .thenReturn(Optional.of(new AlocacaoAtiva(42L, 3L, "Fulano")));
        when(alocacaoRepository.encerrar(conexao, 42L)).thenReturn(false);
        usuarioExisteNaConexao();

        RegraDeNegocioException e = assertThrows(RegraDeNegocioException.class,
                () -> service.devolver("PAT-1", ADMIN_ID));

        assertEquals("item não está alocado", e.getMessage());
        verify(conexao, never()).commit();
    }

    @Test
    void entregar_falhaNaAuditoria_fazRollback() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L)).thenReturn(Optional.empty());
        when(alocacaoRepository.criar(conexao, 10L, 3L, ADMIN_ID)).thenReturn(55L);
        doThrow(new IllegalStateException("falha auditoria")).when(auditoriaService)
                .registrarEntrega(any(), anyLong(), anyString(), anyLong(), anyString(), anyString(),
                        anyLong(), anyString(), anyLong());

        assertThrows(IllegalStateException.class, () -> service.entregar("PAT-1", 3L, ADMIN_ID));

        verify(conexao).rollback();
        verify(conexao, never()).commit();
    }

    @Test
    void entregar_restauraAutoCommitNoFinally() throws SQLException {
        itemExiste("equipamento");
        usuarioExiste();
        when(conexao.getAutoCommit()).thenReturn(true);
        when(alocacaoRepository.buscarAtivaPorEquipamento(conexao, 10L)).thenReturn(Optional.empty());
        when(alocacaoRepository.criar(conexao, 10L, 3L, ADMIN_ID)).thenReturn(55L);

        service.entregar("PAT-1", 3L, ADMIN_ID);

        org.mockito.InOrder ordem = org.mockito.Mockito.inOrder(conexao);
        ordem.verify(conexao).setAutoCommit(false);
        ordem.verify(conexao).commit();
        ordem.verify(conexao).setAutoCommit(true);
    }
}
