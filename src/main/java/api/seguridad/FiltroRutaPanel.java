package api.seguridad;

import config.RutaPanel;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Publica el panel del personal en su ruta secreta ({@link RutaPanel}):
 * - "/&lt;ruta&gt;/..." sirve internamente los archivos de "/admin/...".
 * - "/admin" responde 404, como si no existiera (y queda registrado en el log).
 * - Las páginas del panel llevan "X-Robots-Tag: noindex" para que los buscadores no las muestren.
 * La API ("/api/...") sigue protegida por sesión, verificación en dos pasos, roles y límite de intentos.
 */
public class FiltroRutaPanel extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(FiltroRutaPanel.class);
    private static final String ORIGINAL = "/" + RutaPanel.PREDETERMINADA;
    private static final String NO_INDEXAR = "noindex, nofollow";

    private final String base;
    private final boolean secreta;

    public FiltroRutaPanel(String ruta) {
        this.base = "/" + ruta;
        this.secreta = RutaPanel.esSecreta(ruta);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        boolean original = uri.equals(ORIGINAL) || uri.startsWith(ORIGINAL + "/");
        if (!secreta) {
            if (original) {
                response.setHeader("X-Robots-Tag", NO_INDEXAR);
            }
            chain.doFilter(request, response);
            return;
        }
        if (original) {
            LOG.warn("Intento de abrir el panel por la ruta pública: {} ip={}", uri, request.getRemoteAddr());
            noEncontrado(response);
            return;
        }
        if (uri.equals(base)) {
            response.sendRedirect(base + "/");
            return;
        }
        if (uri.startsWith(base + "/")) {
            String resto = uri.substring(base.length());
            response.setHeader("X-Robots-Tag", NO_INDEXAR);
            String destino = resto.equals("/") ? ORIGINAL + "/index.html" : ORIGINAL + resto;
            request.getRequestDispatcher(destino).forward(request, response);
            return;
        }
        chain.doFilter(request, response);
    }

    private static void noEncontrado(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setContentType("text/html;charset=UTF-8");
        response.getOutputStream().write(("<!DOCTYPE html><html lang=\"es\"><meta charset=\"utf-8\">"
                + "<title>Página no encontrada</title><body style=\"font-family:sans-serif;text-align:center;"
                + "padding:60px\"><h1>404</h1><p>La página no existe.</p><p><a href=\"/\">Ir al inicio</a></p>"
                + "</body></html>").getBytes(StandardCharsets.UTF_8));
    }
}
