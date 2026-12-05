package api.rest;

import api.rest.ManejadorErrores.NoAutenticadoException;
import api.rest.Solicitudes.Codigo;
import api.rest.Solicitudes.Login;
import api.rest.Solicitudes.Mensaje;
import api.rest.Solicitudes.Olvido;
import api.rest.Solicitudes.PasoCodigo;
import api.rest.Solicitudes.Restablecer;
import api.rest.Solicitudes.Sesion;
import api.rest.Solicitudes.TokenGoogle;
import api.seguridad.SesionInterceptor;
import api.seguridad.VerificadorFirebase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import model.Usuario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import security.LimitadorIntentos;
import security.Permisos;
import security.Rol;
import service.AuthService;
import service.CuentaService;
import service.RestablecimientoService;

import java.time.Duration;
import java.time.Instant;

/**
 * Inicio de sesión del personal:
 * 1. Contraseña (o Google mediante Firebase, si el correo está autorizado).
 * 2. Si la cuenta tiene verificación en dos pasos, el código de la app autenticadora.
 * Solo después de ambos pasos se crea la sesión con el rol.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private static final Logger LOG = LoggerFactory.getLogger(AuthRestController.class);

    /** Usuario que pasó la contraseña pero aún no el código (no tiene acceso a nada). */
    private static final String PENDIENTE_ID = "pendiente2fa";
    private static final String PENDIENTE_DESDE = "pendiente2faDesde";
    private static final Duration PLAZO_CODIGO = Duration.ofMinutes(5);

    private final AuthService authService;
    private final CuentaService cuentas;
    private final RestablecimientoService restablecimiento;
    private final VerificadorFirebase firebase;

    private final LimitadorIntentos limiteOlvido = new LimitadorIntentos(5, Duration.ofMinutes(15));
    private final LimitadorIntentos limiteGoogle = new LimitadorIntentos(20, Duration.ofMinutes(10));

    public AuthRestController(AuthService authService, CuentaService cuentas,
                              RestablecimientoService restablecimiento, VerificadorFirebase firebase) {
        this.authService = authService;
        this.cuentas = cuentas;
        this.restablecimiento = restablecimiento;
        this.firebase = firebase;
    }

    @PostMapping("/login")
    public ResponseEntity<Object> login(@RequestBody Login datos, HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        Usuario usuario;
        try {
            usuario = authService.iniciarSesion(datos.usuario(), datos.contrasena(), ip);
        } catch (IllegalArgumentException e) {
            LOG.warn("Inicio de sesión fallido: usuario={} ip={}", paraLog(datos.usuario()), ip);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new Mensaje(e.getMessage()));
        } catch (SecurityException e) {
            LOG.warn("Inicio de sesión bloqueado por intentos: usuario={} ip={}", paraLog(datos.usuario()), ip);
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(new Mensaje(e.getMessage()));
        }
        return continuar(usuario, request, "contraseña");
    }

    /** Google (Firebase): el token se verifica aquí; el navegador no puede inventar la identidad. */
    @PostMapping("/google")
    public ResponseEntity<Object> google(@RequestBody TokenGoogle datos, HttpServletRequest request) {
        controlar(limiteGoogle, request);
        VerificadorFirebase.Identidad identidad = firebase.verificar(datos.idToken());
        Usuario usuario;
        try {
            usuario = authService.iniciarSesionConCorreo(identidad.email());
        } catch (IllegalArgumentException e) {
            LOG.warn("Google no autorizado en el panel: email={} ip={}", paraLog(identidad.email()), request.getRemoteAddr());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new Mensaje(e.getMessage()));
        }
        return continuar(usuario, request, "Google");
    }

    /** Segundo paso: código de 6 dígitos de la app autenticadora. */
    @PostMapping("/codigo")
    public ResponseEntity<Object> codigo(@RequestBody Codigo datos, HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        Object id = sesion == null ? null : sesion.getAttribute(PENDIENTE_ID);
        Object desde = sesion == null ? null : sesion.getAttribute(PENDIENTE_DESDE);
        if (!(id instanceof Integer idUsuario) || !(desde instanceof Instant inicio)
                || Instant.now().isAfter(inicio.plus(PLAZO_CODIGO))) {
            throw new NoAutenticadoException("El tiempo para ingresar el código venció. Inicie sesión de nuevo.");
        }
        Usuario usuario = cuentas.obtener(idUsuario);
        try {
            authService.verificarSegundoFactor(usuario, datos.codigo(), request.getRemoteAddr());
        } catch (IllegalArgumentException e) {
            LOG.warn("Código 2FA incorrecto: usuario={} ip={}", usuario.getUsuario(), request.getRemoteAddr());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new Mensaje(e.getMessage()));
        }
        return ResponseEntity.ok(crearSesion(usuario, request, "contraseña + código 2FA"));
    }

    @PostMapping("/olvide")
    public Mensaje olvide(@RequestBody Olvido datos, HttpServletRequest request) {
        controlar(limiteOlvido, request);
        LOG.info("Solicitud para restablecer contraseña: dato={} ip={}", paraLog(datos.usuario()), request.getRemoteAddr());
        return new Mensaje(restablecimiento.solicitar(datos.usuario()));
    }

    @PostMapping("/restablecer")
    public Mensaje restablecer(@RequestBody Restablecer datos, HttpServletRequest request) {
        controlar(limiteOlvido, request);
        restablecimiento.restablecer(datos.token(), datos.contrasena());
        LOG.info("Contraseña restablecida con enlace de correo: ip={}", request.getRemoteAddr());
        return new Mensaje("Contraseña actualizada. Ya puede iniciar sesión.");
    }

    @PostMapping("/logout")
    public Mensaje logout(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.invalidate();
        }
        return new Mensaje("Sesión cerrada.");
    }

    @GetMapping("/sesion")
    public ResponseEntity<Object> sesion(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        Object id = sesion == null ? null : sesion.getAttribute(SesionInterceptor.ATRIBUTO_ID);
        if (!(id instanceof Integer idUsuario)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new Mensaje("Debe iniciar sesión."));
        }
        return ResponseEntity.ok(vista(cuentas.obtener(idUsuario), authService.isDosPasosObligatorio()));
    }

    // ----- Ayudantes -----

    private ResponseEntity<Object> continuar(Usuario usuario, HttpServletRequest request, String metodo) {
        if (authService.requiereSegundoFactor(usuario)) {
            HttpSession sesion = nuevaSesion(request);
            sesion.setAttribute(PENDIENTE_ID, usuario.getIdUsuario());
            sesion.setAttribute(PENDIENTE_DESDE, Instant.now());
            return ResponseEntity.ok(new PasoCodigo(true,
                    "Ingrese el código de 6 dígitos de su app autenticadora."));
        }
        return ResponseEntity.ok(crearSesion(usuario, request, metodo));
    }

    private Sesion crearSesion(Usuario usuario, HttpServletRequest request, String metodo) {
        HttpSession sesion = nuevaSesion(request);
        sesion.setAttribute(SesionInterceptor.ATRIBUTO_ID, usuario.getIdUsuario());
        sesion.setAttribute(SesionInterceptor.ATRIBUTO_USUARIO, usuario.getUsuario());
        sesion.setAttribute(SesionInterceptor.ATRIBUTO_ROL, usuario.getRol());
        if (usuario.isDebeCambiarContrasena()) {
            sesion.setAttribute(SesionInterceptor.ATRIBUTO_CAMBIO_OBLIGATORIO, Boolean.TRUE);
        }
        if (authService.debeConfigurarDosPasos(usuario)) {
            sesion.setAttribute(SesionInterceptor.ATRIBUTO_CONFIGURAR_DOS_PASOS, Boolean.TRUE);
        }
        LOG.info("Inicio de sesión: usuario={} rol={} método={} ip={}", usuario.getUsuario(), usuario.getRol(),
                metodo, request.getRemoteAddr());
        return vista(usuario, authService.isDosPasosObligatorio());
    }

    /** Nueva sesión con nuevo id en cada paso: evita la fijación de sesión. */
    private static HttpSession nuevaSesion(HttpServletRequest request) {
        HttpSession anterior = request.getSession(false);
        if (anterior != null) {
            anterior.invalidate();
        }
        return request.getSession(true);
    }

    static Sesion vista(Usuario u, boolean dosPasosObligatorio) {
        Rol rol = u.getRol();
        return new Sesion(u.getUsuario(), rol.name(), rol.getDescripcion(),
                Permisos.modificables(rol).stream().map(Enum::name).sorted().toList(),
                u.getEmail(), u.isTotpActivo(), u.isDebeCambiarContrasena(),
                dosPasosObligatorio, dosPasosObligatorio && !u.isTotpActivo());
    }

    private static void controlar(LimitadorIntentos limitador, HttpServletRequest request) {
        if (!limitador.intentar(request.getRemoteAddr())) {
            throw new SecurityException("Demasiadas solicitudes. Espere unos minutos e intente de nuevo.");
        }
    }

    /** Evita que alguien escriba líneas falsas en el log usando saltos de línea en el usuario. */
    static String paraLog(String texto) {
        if (texto == null) {
            return "(vacío)";
        }
        String limpio = texto.replaceAll("[\\r\\n\\t]", "_");
        return limpio.length() > 50 ? limpio.substring(0, 50) + "…" : limpio;
    }
}
