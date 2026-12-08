package com.almoxaf.api.service;

import com.almoxaf.api.dto.AdministradorCreateRequestDTO;
import com.almoxaf.api.dto.AdministradorResponseDTO;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.Administrador;
import com.almoxaf.api.repository.AdministradorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdministradorServiceTest {

    private AdministradorRepository administradorRepository;
    private AdministradorService administradorService;

    @BeforeEach
    void montarDependencias() {
        administradorRepository = mock(AdministradorRepository.class);
        administradorService = new AdministradorService(administradorRepository);
    }

    private AdministradorCreateRequestDTO dadosValidos() {
        AdministradorCreateRequestDTO dto = new AdministradorCreateRequestDTO();
        dto.setNome("Ana Beatriz Costa");
        dto.setSenha("MinhaSenha42");
        return dto;
    }

    private Administrador administradorSalvo(String perfil) {
        return new Administrador(1L, "Ana Beatriz Costa", "ana.costa", "hash", perfil, null);
    }

    @Test
    void criarSemPerfilCaiParaComum() {
        AdministradorCreateRequestDTO dto = dadosValidos();
        when(administradorRepository.buscarPorUsuario(anyString())).thenReturn(Optional.empty());
        when(administradorRepository.criar(anyString(), anyString(), anyString(), eq("COMUM")))
                .thenReturn(administradorSalvo("COMUM"));

        AdministradorResponseDTO resultado = administradorService.criar(dto);

        assertEquals("COMUM", resultado.getPerfil());
        verify(administradorRepository).criar(anyString(), anyString(), anyString(), eq("COMUM"));
    }

    @Test
    void criarComPerfilAdminCadastraMaisUmAdminMaster() {
        AdministradorCreateRequestDTO dto = dadosValidos();
        dto.setPerfil("ADMIN");
        when(administradorRepository.buscarPorUsuario(anyString())).thenReturn(Optional.empty());
        when(administradorRepository.criar(anyString(), anyString(), anyString(), eq("ADMIN")))
                .thenReturn(administradorSalvo("ADMIN"));

        AdministradorResponseDTO resultado = administradorService.criar(dto);

        assertEquals("ADMIN", resultado.getPerfil());
        verify(administradorRepository).criar(anyString(), anyString(), anyString(), eq("ADMIN"));
    }

    @Test
    void criarComPerfilInvalidoRejeita() {
        AdministradorCreateRequestDTO dto = dadosValidos();
        dto.setPerfil("SUPER_ADMIN");

        assertThrows(RegraDeNegocioException.class, () -> administradorService.criar(dto));
        verify(administradorRepository, never()).criar(any(), any(), any(), any());
    }

    @Test
    void promoverParaAdminAtualizaPerfilDeUsuarioComum() {
        Administrador comum = administradorSalvo("COMUM");
        when(administradorRepository.buscarPorId(1L)).thenReturn(Optional.of(comum));

        AdministradorResponseDTO resultado = administradorService.promoverParaAdmin(1L);

        assertEquals("ADMIN", resultado.getPerfil());
        verify(administradorRepository).atualizarPerfil(1L, "ADMIN");
    }

    @Test
    void promoverParaAdminJaAdminRejeita() {
        Administrador jaAdmin = administradorSalvo("ADMIN");
        when(administradorRepository.buscarPorId(1L)).thenReturn(Optional.of(jaAdmin));

        assertThrows(RegraDeNegocioException.class, () -> administradorService.promoverParaAdmin(1L));
        verify(administradorRepository, never()).atualizarPerfil(anyLong(), any());
    }

    @Test
    void promoverParaAdminUsuarioInexistenteRejeita() {
        when(administradorRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(RegraDeNegocioException.class, () -> administradorService.promoverParaAdmin(99L));
    }
}
