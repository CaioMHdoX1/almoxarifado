package com.almoxaf.api.exception;

import com.almoxaf.api.util.JsonResponseWriter;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Ponto único onde uma exceção vira resposta HTTP. Todo {@code controller}
 * deve envolver sua lógica em try/catch e chamar {@link #responder} no
 * catch, em vez de montar a resposta de erro na mão:
 *
 * <pre>{@code
 * try {
 *     var resultado = service.algumaOperacao(...);
 *     JsonResponseWriter.writeData(resp, resultado);
 * } catch (Exception e) {
 *     ApiExceptionHandler.responder(resp, e);
 * }
 * }</pre>
 */
public final class ApiExceptionHandler {

    private static final Logger LOG = Logger.getLogger(ApiExceptionHandler.class.getName());

    private ApiExceptionHandler() {
    }

    public static void responder(HttpServletResponse resp, Exception e) throws IOException {
        if (e instanceof ApiException apiException) {
            // Erro esperado (regra de negócio) — a mensagem é segura para
            // mostrar ao cliente, foi escrita pensando nisso.
            String sugestao = apiException instanceof RegistroDuplicadoException dup ? dup.getSugestao() : null;
            if (sugestao != null) {
                JsonResponseWriter.writeError(resp, apiException.getMessage(), apiException.getHttpStatus(),
                        java.util.Map.of("sugestao", sugestao));
            } else {
                JsonResponseWriter.writeError(resp, apiException.getMessage(), apiException.getHttpStatus());
            }
            return;
        }

        // Erro inesperado (bug, falha de infraestrutura, etc.) — nunca
        // devolve a mensagem/stacktrace original ao cliente, só loga no
        // servidor e responde algo genérico.
        LOG.log(Level.SEVERE, "Erro não tratado ao processar requisição", e);
        JsonResponseWriter.writeError(
                resp,
                "Ocorreu um erro interno. Tente novamente mais tarde.",
                HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
    }
}
