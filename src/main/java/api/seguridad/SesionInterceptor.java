package api.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;
import security.Permisos;
import security.Permisos.Modulo;
import security.Rol;

import java.util.Map;
import java.util.Set;

/**
 * Autenticación y autorización de la API del panel:
 * - Sin sesión iniciada → 401.
 * - Con sesión, las consultas (GET) están permitidas a todos los roles.
 * - Las operaciones que modifican datos se validan contra {@link Permisos} según el módulo → 403.
 * El navegador oculta los botones que el rol no puede usar, pero la regla real está aquí.
 */
public class SesionInterceptor implements HandlerInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(SesionInterceptor.class);

    public static final String ATRIBUTO_USUARIO = "usuario";
    public static final String ATRIBUTO_ROL = "rol";

    private static final Set<String> METODOS_LECTURA = Set.of("GET", "HEAD");

    /** Prefijo de la ruta → módulo al que pertenece. */
    private static final Map<String, Modulo> MODULOS = Map.of(
            "/api/huespedes", Modulo.HUESPEDES,
            "/api/habitaciones", Modulo.HABITACIONES,
            "/api/servicios", Modulo.SERVICIOS,
            "/api/reservas", Modulo.RESERVAS,
            "/api/consumos", Modulo.RESERVAS,
            "/api/reportes", Modulo.REPORTES);

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        HttpSession sesion = request.getSession(false);
        Object usuario = sesion == null ? null : sesion.getAttribute(ATRIBUTO_USUARIO);
        if (usuario == null) {
            RespuestaJson.escribir(response, HttpServletResponse.SC_UNAUTHORIZED, "Debe iniciar sesión.");
            return false;
        }
        if (METODOS_LECTURA.contains(request.getMethod())) {
            return true;
        }

        Rol rol = (Rol) sesion.getAttribute(ATRIBUTO_ROL);
        Modulo modulo = moduloDe(request.getRequestURI());
        boolean permitido = modulo == null ? rol == Rol.ADMIN : Permisos.puedeModificar(rol, modulo);
        if (!permitido) {
            LOG.warn("Acceso denegado: usuario={} rol={} {} {}", usuario, rol,
                    request.getMethod(), request.getRequestURI());
            RespuestaJson.escribir(response, HttpServletResponse.SC_FORBIDDEN, Permisos.mensajeDenegado(rol));
            return false;
        }
        return true;
    }

    private static Modulo moduloDe(String ruta) {
        return MODULOS.entrySet().stream()
                .filter(e -> ruta.equals(e.getKey()) || ruta.startsWith(e.getKey() + "/"))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }
}
