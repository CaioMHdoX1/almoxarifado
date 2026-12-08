package com.almoxaf.api.exception;

import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.repository.UsuarioRepository;
import com.almoxaf.api.service.UsuarioService;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApiExceptionHandlerTest {

    private HttpServletResponse respostaFalsa() throws Exception {
        HttpServletResponse resp = mock(HttpServletResponse.class);
        when(resp.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
        return resp;
    }

    @Test
    void requisicaoInvalidaResponde400() throws Exception {
        HttpServletResponse resp = respostaFalsa();
        ApiExceptionHandler.responder(resp, new RequisicaoInvalidaException("Informe nome e sobrenome."));
        verify(resp).setStatus(400);
    }

    @Test
    void previsaoComNomeAusenteOuUmaPalavraResponde400() throws Exception {
        UsuarioService service = new UsuarioService(mock(UsuarioRepository.class), mock(EquipamentoRepository.class));
        for (String nome : new String[] {null, "", "Ana"}) {
            HttpServletResponse resp = respostaFalsa();
            try {
                service.previsaoIdentificador(nome);
                throw new AssertionError("deveria lançar");
            } catch (Exception e) {
                ApiExceptionHandler.responder(resp, e);
            }
            verify(resp).setStatus(400);
        }
    }
}
