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
 * - Contraseña inicial o débil → 403 en todo, salvo consultar su cuenta y cambiar la contraseña.
 * - Sin verificación en dos pasos (obligatoria) → 403 en todo, salvo configurarla.
 * - "/api/cuenta" (su propia contraseña y 2FA): cualquier usuario con sesión.
 * - "/api/usuarios" (cuentas del personal): solo ADMIN, incluso para consultar.
 * - Con sesión, las demás consultas (GET) están permitidas a todos los roles.
 * - Las operaciones que modifican datos se validan contra {@link Permisos} según el módulo → 403.
 * El navegador oculta los botones que el rol no puede usar, pero la regla real está aquí.
 */
public class SesionInterceptor implements HandlerInterceptor {

    private static final Logger LOG = LoggerFactory.getLogger(SesionInterceptor.class);

    public static final String ATRIBUTO_ID = "idUsuario";
    public static final String ATRIBUTO_USUARIO = "usuario";
    public static final String ATRIBUTO_ROL = "rol";
    /** Presente mientras el usuario no cambie su contraseña inicial o débil. */
    public static final String ATRIBUTO_CAMBIO_OBLIGATORIO = "debeCambiarContrasena";
    /** Presente mientras el usuario no configure la verificación en dos pasos obligatoria. */
    public static final String ATRIBUTO_CONFIGURAR_DOS_PASOS = "debeConfigurarDosPasos";

    private static final Set<String> RUTAS_CONFIGURAR_DOS_PASOS =
            Set.of("/api/cuenta", "/api/cuenta/dos-pasos/preparar", "/api/cuenta/dos-pasos/activar");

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
        Rol rol = (Rol) sesion.getAttribute(ATRIBUTO_ROL);
        String ruta = request.getRequestURI();
        if (sesion.getAttribute(ATRIBUTO_CAMBIO_OBLIGATORIO) != null
                && !ruta.equals("/api/cuenta") && !ruta.equals("/api/cuenta/contrasena")) {
            RespuestaJson.escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "Debe cambiar su contraseña antes de usar el sistema.");
            return false;
        }
        if (sesion.getAttribute(ATRIBUTO_CONFIGURAR_DOS_PASOS) != null && !RUTAS_CONFIGURAR_DOS_PASOS.contains(ruta)) {
            RespuestaJson.escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "Debe activar la verificación en dos pasos antes de usar el sistema.");
            return false;
        }
        if (ruta.equals("/api/cuenta") || ruta.startsWith("/api/cuenta/")) {
            return true;
        }
        if ((ruta.equals("/api/usuarios") || ruta.startsWith("/api/usuarios/")) && rol != Rol.ADMIN) {
            LOG.warn("Acceso denegado a usuarios: usuario={} rol={} {} {}", usuario, rol, request.getMethod(), ruta);
            RespuestaJson.escribir(response, HttpServletResponse.SC_FORBIDDEN,
                    "Solo el administrador puede gestionar las cuentas del personal.");
            return false;
        }
        if (METODOS_LECTURA.contains(request.getMethod())) {
            return true;
        }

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
