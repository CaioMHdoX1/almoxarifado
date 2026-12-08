package com.almoxaf.api.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.almoxaf.api.dto.UsuarioResponseDTO;
import com.almoxaf.api.model.Usuario;
import org.junit.jupiter.api.Test;

class UsuarioMapperTest {

    @Test
    void deveMapearIdentificadorParaODto() {
        Usuario usuario = new Usuario();
        usuario.setId(1L);
        usuario.setNome("Ana Costa");
        usuario.setIdentificador("ana.costa");
        usuario.setProjeto("Projeto X");

        UsuarioResponseDTO dto = UsuarioMapper.paraResponseDTO(usuario);

        assertEquals("ana.costa", dto.getIdentificador());
    }
}
