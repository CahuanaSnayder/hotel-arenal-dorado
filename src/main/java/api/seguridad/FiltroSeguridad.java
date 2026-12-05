package api.seguridad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.Set;

/**
 * Se ejecuta antes que cualquier controlador:
 *
 * 1. Cabeceras de seguridad en todas las respuestas:
 *    - Content-Security-Policy: el navegador solo ejecuta scripts y estilos del propio sitio
 *      (mitiga XSS aunque alguien lograra inyectar HTML).
 *    - X-Frame-Options / frame-ancestors: nadie puede meter la página en un iframe (clickjacking).
 *    - X-Content-Type-Options, Referrer-Policy, Permissions-Policy, COOP.
 *    - Cache-Control: no-store en la API, para que los datos no queden guardados en el navegador.
 *
 * 2. Protección CSRF para la API: toda petición que modifica datos (POST, PUT, DELETE) debe traer
 *    la cabecera X-Requested-With y, si trae Origin, debe ser el mismo sitio. Un formulario o
 *    enlace malicioso de otro sitio no puede agregar esa cabecera.
 */
public class FiltroSeguridad extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(FiltroSeguridad.class);

    public static final String CABECERA_CSRF = "X-Requested-With";
    private static final Set<String> METODOS_SEGUROS = Set.of("GET", "HEAD", "OPTIONS");

    /**
     * Solo se permiten los orígenes estrictamente necesarios: el propio sitio, las fuentes de Google
     * y Firebase Authentication (SDK en gstatic, API de identidad y ventana de inicio con Google).
     */
    private static final String CSP = String.join("; ",
            "default-src 'self'",
            "script-src 'self' https://www.gstatic.com https://apis.google.com",
            "style-src 'self' https://fonts.googleapis.com",
            "font-src 'self' https://fonts.gstatic.com",
            "img-src 'self' data: https://lh3.googleusercontent.com",
            "connect-src 'self' https://identitytoolkit.googleapis.com https://securetoken.googleapis.com "
                    + "https://www.googleapis.com",
            "frame-src https://*.firebaseapp.com https://*.web.app https://accounts.google.com https://apis.google.com",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        agregarCabeceras(request, response);

        if (request.getRequestURI().startsWith("/api/") && !METODOS_SEGUROS.contains(request.getMethod())
                && !esMismoOrigen(request)) {
            LOG.warn("Petición bloqueada por protección CSRF: {} {} desde {}",
                    request.getMethod(), request.getRequestURI(), request.getRemoteAddr());
            RespuestaJson.escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "Petición rechazada por seguridad. Recargue la página e intente de nuevo.");
            return;
        }
        chain.doFilter(request, response);
    }

    private static void agregarCabeceras(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("Content-Security-Policy", CSP);
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=()");
        // same-origin-allow-popups: permite la ventana emergente de "Continuar con Google"
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin-allow-popups");
        if (request.isSecure()) {
            response.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        }
        if (request.getRequestURI().startsWith("/api/")) {
            response.setHeader("Cache-Control", "no-store");
        }
    }

    private static boolean esMismoOrigen(HttpServletRequest request) {
        if (request.getHeader(CABECERA_CSRF) == null) {
            return false;
        }
        String origen = request.getHeader("Origin");
        if (origen == null) {
            return true; // algunos navegadores no envían Origin en peticiones del mismo sitio
        }
        try {
            // Se compara con la cabecera Host: funciona igual en local y detrás del proxy HTTPS de la nube
            URI uri = URI.create(origen);
            String hostOrigen = uri.getHost() + (uri.getPort() != -1 ? ":" + uri.getPort() : "");
            String host = request.getHeader("Host");
            return uri.getHost() != null && host != null && host.equalsIgnoreCase(hostOrigen);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
