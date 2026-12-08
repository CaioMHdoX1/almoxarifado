package com.almoxaf.api.controller;

import com.almoxaf.api.dto.UsuarioComEquipamentosDTO;
import com.almoxaf.api.dto.UsuarioCreateRequestDTO;
import com.almoxaf.api.dto.UsuarioResponseDTO;
import com.almoxaf.api.config.SessionKeys;
import com.almoxaf.api.exception.ApiExceptionHandler;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.Usuario;
import com.almoxaf.api.repository.AdministradorRepository;
import com.almoxaf.api.service.AuditoriaService;
import com.almoxaf.api.service.UsuarioService;
import com.almoxaf.api.util.JsonMapperFactory;
import com.almoxaf.api.util.JsonResponseWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Rotas de usuários:
 *
 * <ul>
 *   <li>GET    /api/usuarios?nome=xxx → busca por nome, com os equipamentos
 *       alocados a cada usuário encontrado</li>
 *   <li>GET    /api/usuarios/identificador?nome=xxx → prévia do identificador
 *       (disponibilidade e sugestão em caso de conflito)</li>
 *   <li>POST   /api/usuarios → cria um novo usuário (nome, identificador, projeto)</li>
 *   <li>DELETE /api/usuarios/{id} → remove a pessoa (somente ADMIN, bloqueado
 *       se houver alocação; ação registrada na auditoria e não desfazível)</li>
 * </ul>
 *
 * <p>Protegido pelo {@code AuthFilter} — precisa estar logado para acessar
 * (não está na lista de rotas públicas).</p>
 */
@WebServlet({"/api/usuarios", "/api/usuarios/*"})
public class UsuarioServlet extends HttpServlet {

    private final ObjectMapper jsonMapper = JsonMapperFactory.create();
    private final UsuarioService usuarioService = new UsuarioService();
    private final AuditoriaService auditoriaService = new AuditoriaService();
    private final AdministradorRepository administradorRepository = new AdministradorRepository();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            String nome = req.getParameter("nome");
            if ("/identificador".equals(req.getPathInfo())) {
                JsonResponseWriter.writeData(resp, usuarioService.previsaoIdentificador(nome));
                return;
            }
            List<UsuarioComEquipamentosDTO> resultado = usuarioService.buscarPorNome(nome);
            JsonResponseWriter.writeData(resp, resultado);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            UsuarioCreateRequestDTO corpo = jsonMapper.readValue(req.getInputStream(), UsuarioCreateRequestDTO.class);
            UsuarioResponseDTO usuarioCriado = usuarioService.criar(corpo);
            JsonResponseWriter.writeData(resp, usuarioCriado, HttpServletResponse.SC_CREATED);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long id = extrairId(req);
            Usuario removido = usuarioService.remover(id);
            registrarAuditoriaRemocao(req, removido);
            JsonResponseWriter.writeData(resp, Map.of("status", "removido"));
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    private void registrarAuditoriaRemocao(HttpServletRequest req, Usuario removido) {
        HttpSession sessao = req.getSession(false);
        if (sessao != null && sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID) != null) {
            long adminId = (Long) sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID);
            String nome = obterNomeOperador(adminId);
            auditoriaService.registrarRemocaoUsuario(adminId, nome, removido);
        }
    }

    private String obterNomeOperador(long adminId) {
        return administradorRepository.buscarPorId(adminId)
                .map(a -> a.getNome() + " (" + a.getPerfil() + ")")
                .orElse("Operador #" + adminId);
    }

    /** Extrai o {id} de "/{id}" (o pathInfo). Erro de negócio se não vier um número válido. */
    private long extrairId(HttpServletRequest req) {
        String pathInfo = req.getPathInfo(); // ex.: "/42"
        if (pathInfo == null || pathInfo.equals("/")) {
            throw new RegraDeNegocioException("Informe o id do usuário na URL (ex.: /api/usuarios/42).");
        }
        String idBruto = pathInfo.substring(1);
        try {
            return Long.parseLong(idBruto);
        } catch (NumberFormatException e) {
            throw new RegraDeNegocioException("Id de usuário inválido: " + idBruto);
        }
    }
}
