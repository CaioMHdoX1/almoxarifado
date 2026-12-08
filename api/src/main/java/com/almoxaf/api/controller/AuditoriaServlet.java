package com.almoxaf.api.controller;

import com.almoxaf.api.config.SessionKeys;
import com.almoxaf.api.exception.ApiExceptionHandler;
import com.almoxaf.api.model.AcaoAuditoria;
import com.almoxaf.api.service.AuditoriaService;
import com.almoxaf.api.util.JsonResponseWriter;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Endpoints de auditoria acessíveis exclusivamente pelo Admin:
 * - GET  /api/auditoria         → Lista ações recentes registradas
 * - POST /api/auditoria/{id}/desfazer → Desfaz uma ação executada
 */
@WebServlet("/api/auditoria/*")
public class AuditoriaServlet extends HttpServlet {

    private final AuditoriaService auditoriaService = new AuditoriaService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            List<AcaoAuditoria> acoes = auditoriaService.listarRecentes(50);
            JsonResponseWriter.writeData(resp, acoes);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            String pathInfo = req.getPathInfo();
            if (pathInfo != null && pathInfo.matches("^/\\d+/desfazer$")) {
                String[] partes = pathInfo.substring(1).split("/");
                long id = Long.parseLong(partes[0]);
                auditoriaService.desfazer(id);
                JsonResponseWriter.writeData(resp, Map.of("status", "ok", "mensagem", "Ação desfeita com sucesso."));
            } else {
                JsonResponseWriter.writeError(resp, "Rota não encontrada.", HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }
}
