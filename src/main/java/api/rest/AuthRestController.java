package api.rest;

import api.rest.Solicitudes.Login;
import api.rest.Solicitudes.Mensaje;
import api.rest.Solicitudes.Sesion;
import api.seguridad.SesionInterceptor;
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
import security.Permisos;
import security.Rol;
import service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    private static final Logger LOG = LoggerFactory.getLogger(AuthRestController.class);

    private final AuthService authService;

    public AuthRestController(AuthService authService) {
        this.authService = authService;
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

        HttpSession anterior = request.getSession(false);
        if (anterior != null) {
            anterior.invalidate(); // nueva sesión con nuevo id: evita la fijación de sesión
        }
        HttpSession sesion = request.getSession(true);
        sesion.setAttribute(SesionInterceptor.ATRIBUTO_USUARIO, usuario.getUsuario());
        sesion.setAttribute(SesionInterceptor.ATRIBUTO_ROL, usuario.getRol());
        LOG.info("Inicio de sesión: usuario={} rol={} ip={}", usuario.getUsuario(), usuario.getRol(), ip);
        return ResponseEntity.ok(sesion(usuario.getUsuario(), usuario.getRol()));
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
        Object usuario = sesion == null ? null : sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO);
        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new Mensaje("Debe iniciar sesión."));
        }
        return ResponseEntity.ok(sesion(usuario.toString(), (Rol) sesion.getAttribute(SesionInterceptor.ATRIBUTO_ROL)));
    }

    private static Sesion sesion(String usuario, Rol rol) {
        return new Sesion(usuario, rol.name(), rol.getDescripcion(),
                Permisos.modificables(rol).stream().map(Enum::name).sorted().toList());
    }

    /** Evita que alguien escriba líneas falsas en el log usando saltos de línea en el usuario. */
    private static String paraLog(String texto) {
        if (texto == null) {
            return "(vacío)";
        }
        String limpio = texto.replaceAll("[\\r\\n\\t]", "_");
        return limpio.length() > 50 ? limpio.substring(0, 50) + "…" : limpio;
    }
}
