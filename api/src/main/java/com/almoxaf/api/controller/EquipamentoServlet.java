package com.almoxaf.api.controller;

import com.almoxaf.api.config.SessionKeys;
import com.almoxaf.api.dto.AdministradorResponseDTO;
import com.almoxaf.api.dto.AjusteQuantidadeRequestDTO;
import com.almoxaf.api.dto.EquipamentoBuscaResultadoDTO;
import com.almoxaf.api.dto.EquipamentoCreateRequestDTO;
import com.almoxaf.api.dto.EquipamentoResponseDTO;
import com.almoxaf.api.exception.ApiExceptionHandler;
import com.almoxaf.api.exception.RegraDeNegocioException;
import com.almoxaf.api.model.Equipamento;
import com.almoxaf.api.repository.AdministradorRepository;
import com.almoxaf.api.repository.EquipamentoRepository;
import com.almoxaf.api.service.AuditoriaService;
import com.almoxaf.api.service.EquipamentoService;
import com.almoxaf.api.util.JsonMapperFactory;
import com.almoxaf.api.util.JsonResponseWriter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Rotas de equipamentos:
 *
 * <ul>
 *   <li>GET    /api/equipamentos?nome=xxx → busca agrupada por nome, com
 *       total/disponíveis/alocados (se {@code nome} não for informado,
 *       lista tudo — usado pelas telas de Editar/Remover)</li>
 *   <li>GET    /api/equipamentos/codigo/{codigo} → busca exata por código
 *       (patrimônio) — usada pela leitura do QR code</li>
 *   <li>POST   /api/equipamentos      → cria (nome, código, marca)</li>
 *   <li>PUT    /api/equipamentos/{id} → edita</li>
 *   <li>PATCH  /api/equipamentos/{id}/quantidade → ajusta em +1/-1 a
 *       quantidade de um item de almoxarifado (botões "+"/"-" da busca)</li>
 *   <li>DELETE /api/equipamentos/{id} → remove</li>
 * </ul>
 *
 * <p>O mapeamento {@code "/api/equipamentos/*"} cobre tanto a URL exata
 * quanto com sufixo de id — {@code req.getPathInfo()} devolve {@code null}
 * no primeiro caso e {@code "/{id}"} no segundo.</p>
 */
@WebServlet("/api/equipamentos/*")
public class EquipamentoServlet extends HttpServlet {

    private final ObjectMapper jsonMapper = JsonMapperFactory.create();
    private final EquipamentoService equipamentoService = new EquipamentoService();
    private final AuditoriaService auditoriaService = new AuditoriaService();
    private final AdministradorRepository administradorRepository = new AdministradorRepository();
    private final EquipamentoRepository equipamentoRepository = new EquipamentoRepository();

    // HttpServlet não despacha PATCH pra nenhum doXxx específico (método
    // "novo" demais pro Servlet API clássico) — por isso interceptamos
    // aqui, em service(), antes de delegar pro comportamento padrão.
    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        if ("PATCH".equalsIgnoreCase(req.getMethod())) {
            try {
                ajustarQuantidade(req, resp);
            } catch (Exception e) {
                ApiExceptionHandler.responder(resp, e);
            }
            return;
        }
        super.service(req, resp);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            String pathInfo = req.getPathInfo(); // null, ou "/codigo/PAT-00812"

            if (pathInfo != null && pathInfo.startsWith("/codigo/")) {
                String codigo = pathInfo.substring("/codigo/".length());
                EquipamentoResponseDTO resultado = equipamentoService.buscarPorCodigo(codigo);
                JsonResponseWriter.writeData(resp, resultado);
                return;
            }

            String nome = req.getParameter("nome");

            if (nome != null && !nome.isBlank()) {
                List<EquipamentoBuscaResultadoDTO> resultado = equipamentoService.buscarPorNome(nome);
                JsonResponseWriter.writeData(resp, resultado);
            } else {
                List<EquipamentoResponseDTO> todos = equipamentoService.listarTodos();
                JsonResponseWriter.writeData(resp, todos);
            }
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            EquipamentoCreateRequestDTO corpo =
                    jsonMapper.readValue(req.getInputStream(), EquipamentoCreateRequestDTO.class);
            EquipamentoResponseDTO criado = equipamentoService.criar(corpo);

            // Registra auditoria
            registrarAuditoriaCriacao(req, criado);

            JsonResponseWriter.writeData(resp, criado, HttpServletResponse.SC_CREATED);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long id = extrairId(req);
            Equipamento antigo = equipamentoRepository.buscarPorId(id).orElse(null);

            EquipamentoCreateRequestDTO corpo =
                    jsonMapper.readValue(req.getInputStream(), EquipamentoCreateRequestDTO.class);
            EquipamentoResponseDTO atualizado = equipamentoService.editar(id, corpo);

            // Registra auditoria
            if (antigo != null) {
                registrarAuditoriaEdicao(req, antigo, atualizado);
            }

            JsonResponseWriter.writeData(resp, atualizado);
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        try {
            long id = extrairId(req);
            equipamentoService.remover(id);
            JsonResponseWriter.writeData(resp, Map.of("status", "removido"));
        } catch (Exception e) {
            ApiExceptionHandler.responder(resp, e);
        }
    }

    private void ajustarQuantidade(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        long id = extrairIdComSufixo(req, "/quantidade");
        AjusteQuantidadeRequestDTO corpo =
                jsonMapper.readValue(req.getInputStream(), AjusteQuantidadeRequestDTO.class);

        Equipamento antes = equipamentoRepository.buscarPorId(id).orElse(null);
        int qtdAnterior = antes != null && antes.getQuantidade() != null ? antes.getQuantidade() : 0;

        EquipamentoResponseDTO atualizado = equipamentoService.ajustarQuantidade(id, corpo.getDelta());
        int novaQtd = atualizado.getQuantidade() != null ? atualizado.getQuantidade() : 0;

        registrarAuditoriaAjuste(req, id, atualizado.getNome(), corpo.getDelta(), qtdAnterior, novaQtd);

        JsonResponseWriter.writeData(resp, atualizado);
    }

    private void registrarAuditoriaCriacao(HttpServletRequest req, EquipamentoResponseDTO criado) {
        HttpSession sessao = req.getSession(false);
        if (sessao != null && sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID) != null) {
            long adminId = (Long) sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID);
            String nome = obterNomeOperador(adminId);
            auditoriaService.registrarCriacao(adminId, nome, criado);
        }
    }

    private void registrarAuditoriaEdicao(HttpServletRequest req, Equipamento antigo, EquipamentoResponseDTO novo) {
        HttpSession sessao = req.getSession(false);
        if (sessao != null && sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID) != null) {
            long adminId = (Long) sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID);
            String nome = obterNomeOperador(adminId);
            auditoriaService.registrarEdicao(adminId, nome, antigo, novo);
        }
    }

    private void registrarAuditoriaAjuste(HttpServletRequest req, long id, String nomeItem, int delta, int antes, int depois) {
        HttpSession sessao = req.getSession(false);
        if (sessao != null && sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID) != null) {
            long adminId = (Long) sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID);
            String nome = obterNomeOperador(adminId);
            auditoriaService.registrarAjusteQuantidade(adminId, nome, id, nomeItem, delta, antes, depois);
        }
    }

    private String obterNomeOperador(long adminId) {
        return administradorRepository.buscarPorId(adminId)
                .map(a -> a.getNome() + " (" + a.getPerfil() + ")")
                .orElse("Operador #" + adminId);
    }

    /** Extrai o {id} de "/{id}/quantidade" (o pathInfo), exigindo o sufixo informado. */
    private long extrairIdComSufixo(HttpServletRequest req, String sufixo) {
        String pathInfo = req.getPathInfo(); // ex.: "/42/quantidade"
        if (pathInfo == null || !pathInfo.endsWith(sufixo)) {
            throw new RegraDeNegocioException(
                    "Rota inválida — use /api/equipamentos/{id}" + sufixo + ".");
        }
        String idBruto = pathInfo.substring(1, pathInfo.length() - sufixo.length());
        try {
            return Long.parseLong(idBruto);
        } catch (NumberFormatException e) {
            throw new RegraDeNegocioException("Id de equipamento inválido: " + idBruto);
        }
    }

    /** Extrai o {id} de "/{id}" (o pathInfo). Lança erro de negócio se não vier um número válido. */
    private long extrairId(HttpServletRequest req) {
        String pathInfo = req.getPathInfo(); // ex.: "/42"
        if (pathInfo == null || pathInfo.equals("/")) {
            throw new RegraDeNegocioException("Informe o id do equipamento na URL (ex.: /api/equipamentos/42).");
        }
        String idBruto = pathInfo.substring(1); // remove a barra inicial
        try {
            return Long.parseLong(idBruto);
        } catch (NumberFormatException e) {
            throw new RegraDeNegocioException("Id de equipamento inválido: " + idBruto);
        }
    }
}
