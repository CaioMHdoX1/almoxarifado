package com.almoxaf.api.controller;

import com.almoxaf.api.dto.AdministradorCreateRequestDTO;
import com.almoxaf.api.dto.AdministradorPromoverRequestDTO;
import com.almoxaf.api.dto.AdministradorResponseDTO;
import com.almoxaf.api.exception.ApiExceptionHandler;
import com.almoxaf.api.exception.RequisicaoInvalidaException;
import com.almoxaf.api.service.AdministradorService;
import com.almoxaf.api.util.JsonMapperFactory;
import com.almoxaf.api.util.JsonResponseWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * Rotas de administradores:
 *
 * <ul>
 *   <li>GET    /api/administradores          → lista todos os administradores cadastrados</li>
 *   <li>POST   /api/administradores          → cadastra um novo administrador (nome, senha,
 *       perfil opcional — "COMUM" por padrão, "ADMIN" cadastra mais um admin master).
 *       O usuário (login) é gerado automaticamente a partir do nome, no
 *       formato "primeironome.ultimonome".</li>
 *   <li>PUT    /api/administradores/{id}/perfil → promove um administrador existente
 *       (perfil COMUM) a administrador master (perfil ADMIN). Corpo: {"perfil": "ADMIN"}.</li>
 *   <li>DELETE /api/administradores/{id}     → remove um administrador (perfil COMUM apenas)</li>
 * </ul>
 *
 * <p>Protegido pelo {@code AuthFilter} — só quem já está logado como ADMIN
 * pode acessar qualquer rota aqui (não existe rota pública/anônima de
 * cadastro, por segurança).</p>
 */
@WebServlet("/api/administradores/*")
public class AdministradorServlet extends HttpServlet {

    private final ObjectMapper jsonMapper = JsonMapperFactory.create();
    private final AdministradorService administradorService = new AdministradorService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            List<AdministradorResponseDTO> resultado = administradorService.listar();
            JsonResponseWriter.writeData(resp, resultado);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            AdministradorCreateRequestDTO corpo =
                    jsonMapper.readValue(req.getInputStream(), AdministradorCreateRequestDTO.class);
            AdministradorResponseDTO administradorCriado = administradorService.criar(corpo);
            JsonResponseWriter.writeData(resp, administradorCriado, HttpServletResponse.SC_CREATED);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            String pathInfo = req.getPathInfo(); // esperado: "/{id}/perfil"
            long id = extrairIdDeRotaPerfil(pathInfo);

            AdministradorPromoverRequestDTO corpo =
                    jsonMapper.readValue(req.getInputStream(), AdministradorPromoverRequestDTO.class);

            if (!"ADMIN".equalsIgnoreCase(corpo.getPerfil())) {
                JsonResponseWriter.writeError(resp,
                        "Esta rota só promove a ADMIN. Envie {\"perfil\": \"ADMIN\"}.",
                        HttpServletResponse.SC_BAD_REQUEST);
                return;
            }

            AdministradorResponseDTO administradorAtualizado = administradorService.promoverParaAdmin(id);
            JsonResponseWriter.writeData(resp, administradorAtualizado);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            String pathInfo = req.getPathInfo();
            if (pathInfo == null || pathInfo.equals("/")) {
                JsonResponseWriter.writeError(resp, "Informe o id do usuário a remover.", HttpServletResponse.SC_BAD_REQUEST);
                return;
            }
            long id = Long.parseLong(pathInfo.substring(1));
            administradorService.remover(id);
            JsonResponseWriter.writeData(resp, java.util.Map.of("status", "ok"));
        } catch (NumberFormatException e) {
            JsonResponseWriter.writeError(resp, "Id inválido.", HttpServletResponse.SC_BAD_REQUEST);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    /** Espera path info no formato "/{id}/perfil". */
    private long extrairIdDeRotaPerfil(String pathInfo) {
        if (pathInfo == null) {
            throw new RequisicaoInvalidaException("Rota inválida.");
        }
        String[] partes = pathInfo.substring(1).split("/");
        if (partes.length != 2 || !"perfil".equals(partes[1])) {
            throw new RequisicaoInvalidaException("Rota inválida. Use /api/administradores/{id}/perfil.");
        }
        try {
            return Long.parseLong(partes[0]);
        } catch (NumberFormatException e) {
            throw new RequisicaoInvalidaException("Id inválido.");
        }
    }
}
