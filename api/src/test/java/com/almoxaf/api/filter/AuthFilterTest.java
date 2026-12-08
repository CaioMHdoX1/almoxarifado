package com.almoxaf.api.filter;

import com.almoxaf.api.config.SessionKeys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * O Tomcat entrega ao filtro dois caminhos diferentes: {@code getRequestURI()}
 * é o texto cru que o cliente mandou (sem decodificar, com {@code ;parametros}
 * e {@code ..}), enquanto {@code getServletPath()} + {@code getPathInfo()} é o
 * caminho já decodificado e normalizado, o mesmo usado para escolher o servlet.
 * Os mocks abaixo reproduzem esse par para cada requisição, e o filtro precisa
 * decidir pelo caminho que de fato será executado.
 */
class AuthFilterTest {

    private final AuthFilter filtro = new AuthFilter();

    private static HttpServletRequest requisicao(String metodo, String uriCrua,
                                                 String servletPath, String pathInfo,
                                                 HttpSession sessao) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getMethod()).thenReturn(metodo);
        when(req.getContextPath()).thenReturn("");
        when(req.getRequestURI()).thenReturn(uriCrua);
        when(req.getServletPath()).thenReturn(servletPath);
        when(req.getPathInfo()).thenReturn(pathInfo);
        when(req.getSession(false)).thenReturn(sessao);
        return req;
    }

    private static HttpSession sessaoDe(String perfil) {
        HttpSession sessao = mock(HttpSession.class);
        when(sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID)).thenReturn(7L);
        when(sessao.getAttribute(SessionKeys.PERFIL)).thenReturn(perfil);
        return sessao;
    }

    private static HttpServletResponse resposta() throws Exception {
        HttpServletResponse resp = mock(HttpServletResponse.class);
        when(resp.getWriter()).thenReturn(new PrintWriter(new StringWriter()));
        return resp;
    }

    @Test
    void healthSemSessaoSegueAdiante() throws Exception {
        HttpServletRequest req = requisicao("GET", "/api/health", "/api/health", null, null);
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
    }

    @Test
    void loginSemSessaoSegueAdiante() throws Exception {
        HttpServletRequest req = requisicao("POST", "/api/auth/login", "/api/auth", "/login", null);
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
    }

    @Test
    void rotaPrivadaSemSessaoResponde401() throws Exception {
        HttpServletRequest req = requisicao("GET", "/api/usuarios", "/api/usuarios", null, null);
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(401);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void travessiaPartindoDeRotaPublicaNaoDispensaLogin() throws Exception {
        // URI crua começa com /api/health, mas o Tomcat executa /api/usuarios.
        HttpServletRequest req = requisicao("GET", "/api/health/..;/usuarios",
                "/api/usuarios", null, null);
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(401);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void travessiaPartindoDoLoginNaoDispensaLogin() throws Exception {
        HttpServletRequest req = requisicao("GET", "/api/auth/login/..;/../equipamentos",
                "/api/equipamentos", null, null);
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(401);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void usuarioComumNaoAcessaAdministradoresComCaminhoCodificado() throws Exception {
        // %61 = "a": a URI crua não começa com /api/administradores.
        HttpServletRequest req = requisicao("GET", "/api/%61dministradores",
                "/api/administradores", null, sessaoDe("COMUM"));
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(403);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void usuarioComumNaoAcessaAuditoriaComParametroDeCaminho() throws Exception {
        HttpServletRequest req = requisicao("GET", "/api/;x=1/auditoria",
                "/api/auditoria", null, sessaoDe("COMUM"));
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(403);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void usuarioComumNaoRemoveEquipamentoPorTravessia() throws Exception {
        HttpServletRequest req = requisicao("DELETE", "/api/x/..;/equipamentos/5",
                "/api/equipamentos", "/5", sessaoDe("COMUM"));
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(403);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void usuarioComumNaoRemoveUsuarioComCaminhoCodificado() throws Exception {
        HttpServletRequest req = requisicao("DELETE", "/api/%75suarios/3",
                "/api/usuarios", "/3", sessaoDe("COMUM"));
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(resp).setStatus(403);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void administradorAcessaAuditoria() throws Exception {
        HttpServletRequest req = requisicao("GET", "/api/auditoria",
                "/api/auditoria", null, sessaoDe("ADMIN"));
        HttpServletResponse resp = resposta();
        FilterChain chain = mock(FilterChain.class);

        filtro.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
    }
}
