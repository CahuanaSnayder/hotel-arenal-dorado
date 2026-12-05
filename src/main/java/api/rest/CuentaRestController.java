package api.rest;

import api.rest.Solicitudes.CambioContrasena;
import api.rest.Solicitudes.Codigo;
import api.rest.Solicitudes.ConfiguracionDosPasos;
import api.rest.Solicitudes.Contrasena;
import api.rest.Solicitudes.Mensaje;
import api.rest.Solicitudes.Sesion;
import api.seguridad.SesionInterceptor;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import service.CuentaService;
import service.CuentaService.ConfiguracionTotp;

/** "Mi cuenta": cada usuario del personal administra su contraseña y su verificación en dos pasos. */
@RestController
@RequestMapping("/api/cuenta")
public class CuentaRestController {

    private static final Logger LOG = LoggerFactory.getLogger(CuentaRestController.class);
    /** Clave TOTP generada pero aún no confirmada: vive solo en la sesión del servidor. */
    private static final String TOTP_PENDIENTE = "totpPendiente";

    private final CuentaService cuentas;

    public CuentaRestController(CuentaService cuentas) {
        this.cuentas = cuentas;
    }

    @GetMapping
    public Sesion datos(HttpSession sesion) {
        return AuthRestController.vista(cuentas.obtener(id(sesion)), cuentas.isDosPasosObligatorio());
    }

    @PostMapping("/contrasena")
    public Mensaje cambiarContrasena(@RequestBody CambioContrasena d, HttpSession sesion) {
        cuentas.cambiarContrasena(id(sesion), d.actual(), d.nueva());
        sesion.removeAttribute(SesionInterceptor.ATRIBUTO_CAMBIO_OBLIGATORIO);
        LOG.info("Contraseña cambiada: usuario={}", sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Contraseña actualizada.");
    }

    @PostMapping("/dos-pasos/preparar")
    public ConfiguracionDosPasos prepararDosPasos(HttpSession sesion) {
        ConfiguracionTotp c = cuentas.prepararTotp(id(sesion));
        sesion.setAttribute(TOTP_PENDIENTE, c.secreto());
        return new ConfiguracionDosPasos(c.secreto(), c.qr());
    }

    @PostMapping("/dos-pasos/activar")
    public Mensaje activarDosPasos(@RequestBody Codigo d, HttpSession sesion) {
        Object secreto = sesion.getAttribute(TOTP_PENDIENTE);
        cuentas.activarTotp(id(sesion), secreto == null ? null : secreto.toString(), d.codigo());
        sesion.removeAttribute(TOTP_PENDIENTE);
        sesion.removeAttribute(SesionInterceptor.ATRIBUTO_CONFIGURAR_DOS_PASOS);
        LOG.info("2FA activado: usuario={}", sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Verificación en dos pasos activada. Desde ahora se pedirá el código al ingresar.");
    }

    @PostMapping("/dos-pasos/desactivar")
    public Mensaje desactivarDosPasos(@RequestBody Contrasena d, HttpSession sesion) {
        cuentas.desactivarTotp(id(sesion), d.contrasena());
        LOG.warn("2FA desactivado: usuario={}", sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Verificación en dos pasos desactivada.");
    }

    private static int id(HttpSession sesion) {
        return (Integer) sesion.getAttribute(SesionInterceptor.ATRIBUTO_ID);
    }
}
