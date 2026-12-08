package com.almoxaf.api.controller;

import com.almoxaf.api.config.SessionKeys;
import com.almoxaf.api.dto.AlocacaoResultadoDTO;
import com.almoxaf.api.dto.DevolucaoRequestDTO;
import com.almoxaf.api.dto.EntregaRequestDTO;
import com.almoxaf.api.exception.ApiExceptionHandler;
import com.almoxaf.api.service.AlocacaoService;
import com.almoxaf.api.util.JsonMapperFactory;
import com.almoxaf.api.util.JsonResponseWriter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * Rotas de alocação:
 * <ul>
 *   <li>POST /api/alocacoes            → entrega ({codigo, usuarioId}) → 201</li>
 *   <li>POST /api/alocacoes/devolucao  → devolução ({codigo}) → 200</li>
 * </ul>
 * O id do administrador vem só da sessão; qualquer valor no corpo é ignorado.
 */
@WebServlet({"/api/alocacoes", "/api/alocacoes/*"})
public class AlocacaoServlet extends HttpServlet {

    private final ObjectMapper jsonMapper = JsonMapperFactory.create();
    private final AlocacaoService alocacaoService = new AlocacaoService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            Long adminId = administradorDaSessao(req);
            if (adminId == null) {
                JsonResponseWriter.writeError(resp, "não autenticado", HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }

            String pathInfo = req.getPathInfo();
            boolean devolucao;
            if (pathInfo == null || pathInfo.equals("/")) {
                devolucao = false;
            } else if (pathInfo.equals("/devolucao")) {
                devolucao = true;
            } else {
                JsonResponseWriter.writeError(resp, "rota não encontrada", HttpServletResponse.SC_NOT_FOUND);
                return;
            }

            JsonNode corpo = lerCorpo(req);
            if (corpo == null || !corpo.isObject()) {
                erro400(resp, "corpo da requisição inválido");
                return;
            }
            String codigo = lerCodigo(corpo);
            if (codigo == null) {
                erro400(resp, "codigo é obrigatório");
                return;
            }

            if (devolucao) {
                DevolucaoRequestDTO dto = new DevolucaoRequestDTO(codigo);
                AlocacaoResultadoDTO r = alocacaoService.devolver(dto.codigo(), adminId);
                JsonResponseWriter.writeData(resp, r);
                return;
            }

            Long usuarioId = lerUsuarioId(corpo);
            if (usuarioId == null) {
                erro400(resp, "usuarioId inválido");
                return;
            }
            EntregaRequestDTO dto = new EntregaRequestDTO(codigo, usuarioId);
            AlocacaoResultadoDTO r = alocacaoService.entregar(dto.codigo(), dto.usuarioId(), adminId);
            JsonResponseWriter.writeData(resp, r, HttpServletResponse.SC_CREATED);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    private Long administradorDaSessao(HttpServletRequest req) {
        HttpSession sessao = req.getSession(false);
        if (sessao == null) return null;
        Object id = sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID);
        return id instanceof Long l ? l : null;
    }

    /** Devolve null se o corpo estiver ausente ou não for JSON válido. */
    private JsonNode lerCorpo(HttpServletRequest req) {
        try {
            JsonNode n = jsonMapper.readTree(req.getInputStream());
            return (n == null || n.isMissingNode() || n.isNull()) ? null : n;
        } catch (IOException e) {
            return null;
        }
    }

    private String lerCodigo(JsonNode corpo) {
        JsonNode n = corpo.get("codigo");
        if (n == null || !n.isTextual() || n.asText().isBlank()) return null;
        return n.asText().trim();
    }

    /** Só aceita inteiro positivo (número JSON inteiro). */
    private Long lerUsuarioId(JsonNode corpo) {
        JsonNode n = corpo.get("usuarioId");
        if (n == null || !n.isIntegralNumber() || !n.canConvertToLong()) return null;
        long v = n.asLong();
        return v > 0 ? v : null;
    }

    private void erro400(HttpServletResponse resp, String msg) throws IOException {
        JsonResponseWriter.writeError(resp, msg, HttpServletResponse.SC_BAD_REQUEST);
    }
}
