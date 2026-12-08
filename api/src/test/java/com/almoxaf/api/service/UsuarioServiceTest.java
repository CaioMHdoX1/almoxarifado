package com.almoxaf.api.service;

import com.almoxaf.api.dto.UsuarioCreateRequestDTO;
import com.almoxaf.api.exception.RecursoNaoEncontradoException;
import com.almoxaf.api.exception.RegistroDuplicadoException;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.exception.RequisicaoInvalidaException;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UsuarioServiceTest {

    private UsuarioRepository usuarioRepository;
    private EquipamentoRepository equipamentoRepository;
    private UsuarioService usuarioService;

    @BeforeEach
    void montarDependencias() {
        usuarioRepository = mock(UsuarioRepository.class);
        equipamentoRepository = mock(EquipamentoRepository.class);
        usuarioService = new UsuarioService(usuarioRepository, equipamentoRepository);
    }

    private UsuarioCreateRequestDTO dadosValidos() {
        UsuarioCreateRequestDTO dto = new UsuarioCreateRequestDTO();
        dto.setNome("Ana Beatriz Costa");
        dto.setIdentificador("ana.costa");
        dto.setProjeto("Projeto Orion");
        return dto;
    }

    @Test
    void deveRejeitarIdentificadorInvalido() {
        for (String invalido : new String[] {"Ana.Costa", "ana", "ana..costa"}) {
            UsuarioCreateRequestDTO dto = dadosValidos();
            dto.setIdentificador(invalido);
            assertThrows(RegraDeNegocioException.class, () -> usuarioService.criar(dto), invalido);
        }
    }

    @Test
    void deveRejeitarIdentificadorComMaisDe100Caracteres() {
        UsuarioCreateRequestDTO dto = dadosValidos();
        dto.setIdentificador("a".repeat(60) + "." + "b".repeat(60));
        assertThrows(RegraDeNegocioException.class, () -> usuarioService.criar(dto));
        verify(usuarioRepository, never()).criar(any(), any(), any());
    }

    @Test
    void previsaoComIdentificadorAcimaDe100CaracteresRejeitaComRequisicaoInvalida() {
        String nome = "a".repeat(60) + " " + "b".repeat(60);
        assertThrows(RequisicaoInvalidaException.class, () -> usuarioService.previsaoIdentificador(nome));
    }

    @Test
    void deveRejeitarNomeMuitoCurto() {
        UsuarioCreateRequestDTO dto = dadosValidos();
        dto.setNome("Jo");

        assertThrows(RegraDeNegocioException.class, () -> usuarioService.criar(dto));
    }

    @Test
    void deveRejeitarProjetoVazio() {
        UsuarioCreateRequestDTO dto = dadosValidos();
        dto.setProjeto("   ");

        assertThrows(RegraDeNegocioException.class, () -> usuarioService.criar(dto));
    }

    @Test
    void deveRejeitarIdentificadorJaCadastradoComSugestao() {
        UsuarioCreateRequestDTO dto = dadosValidos();
        dto.setNome("Joao de Souza Lima");
        dto.setIdentificador("joao.lima");
        when(usuarioRepository.buscarPorIdentificador("joao.lima")).thenReturn(Optional.of(new Usuario()));
        when(usuarioRepository.buscarPorIdentificador("joao.souza")).thenReturn(Optional.empty());

        RegistroDuplicadoException e = assertThrows(RegistroDuplicadoException.class,
                () -> usuarioService.criar(dto));

        assertEquals("joao.souza", e.getSugestao());
    }

    @Test
    void deveConverterViolacaoUniqueEmSugestao() {
        UsuarioCreateRequestDTO dto = dadosValidos();
        dto.setNome("Joao de Souza Lima");
        dto.setIdentificador("joao.lima");
        when(usuarioRepository.buscarPorIdentificador(any())).thenReturn(Optional.empty());
        when(usuarioRepository.criar("Joao de Souza Lima", "joao.lima", "Projeto Orion"))
                .thenThrow(new RegistroDuplicadoException("duplicado"));

        RegistroDuplicadoException e = assertThrows(RegistroDuplicadoException.class,
                () -> usuarioService.criar(dto));

        assertEquals("joao.souza", e.getSugestao());
    }

    @Test
    void deveSalvarIdentificadorNormalizado() {
        UsuarioCreateRequestDTO dto = dadosValidos();
        dto.setIdentificador("  ana.costa ");
        when(usuarioRepository.buscarPorIdentificador("ana.costa")).thenReturn(Optional.empty());

        Usuario usuarioSalvo = new Usuario();
        usuarioSalvo.setId(1L);
        usuarioSalvo.setNome("Ana Beatriz Costa");
        usuarioSalvo.setIdentificador("ana.costa");
        usuarioSalvo.setProjeto("Projeto Orion");
        when(usuarioRepository.criar("Ana Beatriz Costa", "ana.costa", "Projeto Orion"))
                .thenReturn(usuarioSalvo);

        usuarioService.criar(dto);

        verify(usuarioRepository).criar("Ana Beatriz Costa", "ana.costa", "Projeto Orion");
    }

    @Test
    void previsaoDisponivel() {
        when(usuarioRepository.buscarPorIdentificador("ana.costa")).thenReturn(Optional.empty());

        var p = usuarioService.previsaoIdentificador("Ana Beatriz Costa");

        assertEquals("ana.costa", p.getIdentificador());
        assertTrue(p.isDisponivel());
        assertNull(p.getSugestao());
    }

    @Test
    void previsaoOcupadaComSugestaoLivre() {
        when(usuarioRepository.buscarPorIdentificador("ana.costa")).thenReturn(Optional.of(new Usuario()));
        when(usuarioRepository.buscarPorIdentificador("ana.beatriz")).thenReturn(Optional.empty());

        var p = usuarioService.previsaoIdentificador("Ana Beatriz Costa");

        assertFalse(p.isDisponivel());
        assertEquals("ana.beatriz", p.getSugestao());
    }

    @Test
    void previsaoOcupadaESugestaoTambemOcupadaDevolveSemSugestao() {
        when(usuarioRepository.buscarPorIdentificador(any())).thenReturn(Optional.of(new Usuario()));

        var p = usuarioService.previsaoIdentificador("Ana Beatriz Costa");

        assertFalse(p.isDisponivel());
        assertNull(p.getSugestao());
    }

    @Test
    void previsaoNomeDeUmaPalavraRejeita() {
        var e = assertThrows(RequisicaoInvalidaException.class, () -> usuarioService.previsaoIdentificador("Ana"));
        assertEquals(400, e.getHttpStatus());
    }

    @Test
    void previsaoNomeNuloRejeitaComRequisicaoInvalida() {
        assertThrows(RequisicaoInvalidaException.class, () -> usuarioService.previsaoIdentificador(null));
    }

    @Test
    void buscaPorNomeDeveTrazerEquipamentosDeCadaUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Ana Beatriz Costa");
        usuario.setIdentificador("ana.costa");
        usuario.setProjeto("Projeto Orion");

        when(usuarioRepository.buscarPorNomeContendo("Ana")).thenReturn(List.of(usuario));
        when(equipamentoRepository.listarPorUsuarioId(1L)).thenReturn(List.of());

        var resultado = usuarioService.buscarPorNome("Ana");

        assertEquals(1, resultado.size());
        assertEquals("Ana Beatriz Costa", resultado.get(0).getUsuario().getNome());
    }

    @Test
    void buscaComTermoVazioDeveLancarErro() {
        assertThrows(RegraDeNegocioException.class, () -> usuarioService.buscarPorNome("  "));
    }

    private Usuario usuarioExistente(long id) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome("Ana Beatriz Costa");
        usuario.setIdentificador("ana.costa");
        usuario.setProjeto("Projeto Orion");
        return usuario;
    }

    @Test
    void removerDeveBloquearQuandoPessoaTemAlocacao() {
        when(usuarioRepository.buscarPorId(1L)).thenReturn(Optional.of(usuarioExistente(1L)));
        when(usuarioRepository.possuiAlocacoes(1L)).thenReturn(true);

        assertThrows(RegraDeNegocioException.class, () -> usuarioService.remover(1L));
        verify(usuarioRepository, never()).remover(anyLong());
    }

    @Test
    void removerDeveLancarErroQuandoUsuarioNaoExiste() {
        when(usuarioRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(RecursoNaoEncontradoException.class, () -> usuarioService.remover(99L));
        verify(usuarioRepository, never()).remover(anyLong());
    }

    @Test
    void removerDeveExcluirPessoaSemAlocacaoERetornarSnapshot() {
        Usuario usuario = usuarioExistente(1L);
        when(usuarioRepository.buscarPorId(1L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.possuiAlocacoes(1L)).thenReturn(false);

        Usuario removido = usuarioService.remover(1L);

        verify(usuarioRepository).remover(1L);
        assertSame(usuario, removido);
    }
}
