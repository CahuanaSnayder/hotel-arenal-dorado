package api.rest;

import api.rest.Solicitudes.Mensaje;
import api.rest.Solicitudes.Opcion;
import api.rest.Solicitudes.UsuarioDatos;
import api.rest.Solicitudes.UsuarioVista;
import api.seguridad.SesionInterceptor;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import security.Rol;
import service.UsuarioService;

import java.util.Arrays;
import java.util.List;

/** Cuentas del personal. Solo ADMIN (lo exige SesionInterceptor, también para consultar). */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioRestController {

    private static final Logger LOG = LoggerFactory.getLogger(UsuarioRestController.class);

    private final UsuarioService usuarios;

    public UsuarioRestController(UsuarioService usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping
    public List<UsuarioVista> listar() {
        return usuarios.listar().stream()
                .map(u -> new UsuarioVista(u.getIdUsuario(), u.getUsuario(), u.getEmail(), u.getRol().name(),
                        u.getRol().getDescripcion(), u.isTotpActivo(), u.isDebeCambiarContrasena()))
                .toList();
    }

    @GetMapping("/roles")
    public List<Opcion> roles() {
        return Arrays.stream(Rol.values()).map(r -> new Opcion(r.name(), r.getDescripcion())).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mensaje registrar(@RequestBody UsuarioDatos d, HttpSession sesion) {
        usuarios.registrar(d.usuario(), d.email(), d.rol(), d.contrasena());
        LOG.info("Usuario creado: {} rol={} por={}", d.usuario(), d.rol(), sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Usuario registrado.");
    }

    @PutMapping("/{id}")
    public Mensaje actualizar(@PathVariable int id, @RequestBody UsuarioDatos d, HttpSession sesion) {
        usuarios.actualizar(id, d.email(), d.rol(), idActual(sesion));
        LOG.info("Usuario #{} actualizado: rol={} por={}", id, d.rol(), sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Usuario actualizado.");
    }

    @DeleteMapping("/{id}")
    public Mensaje eliminar(@PathVariable int id, HttpSession sesion) {
        usuarios.eliminar(id, idActual(sesion));
        LOG.info("Usuario #{} eliminado por={}", id, sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Usuario eliminado.");
    }

    @PostMapping("/{id}/quitar-dos-pasos")
    public Mensaje quitarDosPasos(@PathVariable int id, HttpSession sesion) {
        usuarios.quitarDosPasos(id);
        LOG.warn("2FA quitado al usuario #{} por={}", id, sesion.getAttribute(SesionInterceptor.ATRIBUTO_USUARIO));
        return new Mensaje("Se quitó la verificación en dos pasos. El usuario podrá activarla de nuevo.");
    }

    private static int idActual(HttpSession sesion) {
        return (Integer) sesion.getAttribute(SesionInterceptor.ATRIBUTO_ID);
    }
}
