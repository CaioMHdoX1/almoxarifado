package com.almoxaf.api.filter;

import com.almoxaf.api.config.SessionKeys;
import com.almoxaf.api.util.JsonResponseWriter;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.List;

/**
 * Bloqueia acesso a qualquer rota da API que não esteja na lista de rotas
 * públicas, a menos que exista uma sessão válida (usuário logado).
 *
 * <p>Registrado explicitamente no {@code web.xml} (não usa {@code @WebFilter})
 * para garantir que rode <b>depois</b> do {@link CorsFilter} — a ordem dos
 * filtros com anotação não é garantida entre containers, então a ordem real
 * é definida lá.</p>
 */
public class AuthFilter implements Filter {

    // Rotas que não exigem sessão. Comparação exata com o caminho normalizado:
    // prefixo deixaria passar "/api/health/..;/usuarios".
    private static final List<String> ROTAS_PUBLICAS = List.of(
            "/api/health",
            "/api/auth/login"
    );

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String caminho = caminhoNormalizado(req);

        boolean rotaPublica = ROTAS_PUBLICAS.contains(caminho);
        if (rotaPublica) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession sessao = req.getSession(false);
        Object administradorId = sessao != null ? sessao.getAttribute(SessionKeys.ADMINISTRADOR_ID) : null;
        Object perfil = sessao != null ? sessao.getAttribute(SessionKeys.PERFIL) : null;

        if (administradorId == null) {
            JsonResponseWriter.writeError(resp, "Sessão inválida ou expirada. Faça login novamente.",
                    HttpServletResponse.SC_UNAUTHORIZED);
            return; // não deixa a requisição seguir adiante
        }

        // Restrições de autorização para Usuário Comum:
        // 1. Somente ADMIN pode acessar /api/administradores (gestão de usuários do sistema)
        // 2. Somente ADMIN pode excluir equipamentos (DELETE /api/equipamentos/*)
        // 3. Somente ADMIN pode acessar /api/auditoria
        boolean isAdmin = "ADMIN".equals(perfil);

        if (!isAdmin) {
            if (pertenceA(caminho, "/api/administradores") || pertenceA(caminho, "/api/auditoria")) {
                JsonResponseWriter.writeError(resp, "Acesso restrito ao administrador.",
                        HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            if ("DELETE".equalsIgnoreCase(req.getMethod()) && pertenceA(caminho, "/api/equipamentos")) {
                JsonResponseWriter.writeError(resp, "Apenas o administrador pode remover itens.",
                        HttpServletResponse.SC_FORBIDDEN);
                return;
            }
            if ("DELETE".equalsIgnoreCase(req.getMethod()) && pertenceA(caminho, "/api/usuarios")) {
                JsonResponseWriter.writeError(resp, "Apenas o administrador pode remover usuários.",
                        HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        chain.doFilter(request, response);
    }

    /**
     * Caminho que o container de fato vai executar, relativo ao contexto: já
     * decodificado, sem {@code ;parametros} e com {@code ..} resolvido. Não
     * usar {@code getRequestURI()}, que é o texto cru enviado pelo cliente e
     * pode diferir do servlet escolhido (ex.: {@code /api/%61dministradores}).
     */
    private static String caminhoNormalizado(HttpServletRequest req) {
        String servletPath = req.getServletPath();
        String pathInfo = req.getPathInfo();
        return (servletPath == null ? "" : servletPath) + (pathInfo == null ? "" : pathInfo);
    }

    /** {@code true} para a própria rota ou qualquer subcaminho dela. */
    private static boolean pertenceA(String caminho, String rota) {
        return caminho.equals(rota) || caminho.startsWith(rota + "/");
    }
}
