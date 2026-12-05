package api.rest;

import api.rest.ManejadorErrores.NoAutenticadoException;
import api.rest.Solicitudes.ClienteSesion;
import api.rest.Solicitudes.Mensaje;
import api.rest.Solicitudes.ReservaCliente;
import api.rest.Solicitudes.TokenGoogle;
import api.seguridad.VerificadorFirebase;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import model.Habitacion;
import model.Huesped;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import security.LimitadorIntentos;
import service.HabitacionService;
import service.ReservaOnlineService;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Cuenta del cliente en la web pública. El cliente se registra e ingresa con Google o con
 * correo y contraseña (Firebase Authentication, que también envía el correo para restablecer
 * la contraseña). El servidor verifica el token y guarda en la sesión solo el correo verificado.
 */
@RestController
@RequestMapping("/api/cliente")
public class ClienteRestController {

    private static final Logger LOG = LoggerFactory.getLogger(ClienteRestController.class);

    public static final String CLIENTE_EMAIL = "clienteEmail";
    private static final String CLIENTE_NOMBRE = "clienteNombre";

    private final VerificadorFirebase firebase;
    private final ReservaOnlineService reservas;
    private final HabitacionService habitaciones;
    private final LimitadorIntentos limite = new LimitadorIntentos(20, Duration.ofMinutes(10));

    public ClienteRestController(VerificadorFirebase firebase, ReservaOnlineService reservas,
                                 HabitacionService habitaciones) {
        this.firebase = firebase;
        this.reservas = reservas;
        this.habitaciones = habitaciones;
    }

    @PostMapping("/sesion")
    public ClienteSesion iniciar(@RequestBody TokenGoogle datos, HttpServletRequest request) {
        if (!limite.intentar(request.getRemoteAddr())) {
            throw new SecurityException("Demasiados intentos. Espere unos minutos.");
        }
        VerificadorFirebase.Identidad id = firebase.verificar(datos.idToken());
        HttpSession anterior = request.getSession(false);
        if (anterior != null) {
            anterior.invalidate();
        }
        HttpSession sesion = request.getSession(true);
        sesion.setAttribute(CLIENTE_EMAIL, id.email());
        sesion.setAttribute(CLIENTE_NOMBRE, id.nombre());
        LOG.info("Cliente ingresó a la web: email={} proveedor={}", id.email(), id.proveedor());
        return vista(id.email(), id.nombre());
    }

    @GetMapping("/sesion")
    public ClienteSesion actual(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        return vista(email(request), sesion == null ? "" : String.valueOf(sesion.getAttribute(CLIENTE_NOMBRE)));
    }

    @PostMapping("/salir")
    public Mensaje salir(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        if (sesion != null) {
            sesion.removeAttribute(CLIENTE_EMAIL);
            sesion.removeAttribute(CLIENTE_NOMBRE);
        }
        return new Mensaje("Sesión cerrada.");
    }

    @GetMapping("/reservas")
    public List<ReservaCliente> misReservas(HttpServletRequest request) {
        Map<Integer, Habitacion> porId = habitaciones.listar().stream()
                .collect(Collectors.toMap(Habitacion::getIdHabitacion, Function.identity()));
        return reservas.reservasDeCliente(email(request)).stream()
                .map(r -> {
                    Habitacion h = porId.get(r.getIdHabitacion());
                    String nombre = h == null ? "—" : h.getTipo() + " · N.º " + h.getNumero();
                    return new ReservaCliente(r.getIdReserva(), nombre, r.getFechaIngreso(), r.getFechaSalida(),
                            r.getTemporada(), r.getTotal(), r.getEstado());
                })
                .toList();
    }

    @PostMapping("/reservas/{id}/cancelar")
    public Mensaje cancelar(@PathVariable int id, HttpServletRequest request) {
        String email = email(request);
        reservas.cancelarDeCliente(email, id);
        LOG.info("Reserva #{} cancelada por el cliente {}", id, email);
        return new Mensaje("Reserva cancelada.");
    }

    /** Correo verificado del cliente conectado, o null (lo usa también la reserva pública). */
    public static String emailDe(HttpServletRequest request) {
        HttpSession sesion = request.getSession(false);
        Object email = sesion == null ? null : sesion.getAttribute(CLIENTE_EMAIL);
        return email == null ? null : email.toString();
    }

    private static String email(HttpServletRequest request) {
        String email = emailDe(request);
        if (email == null) {
            throw new NoAutenticadoException("Inicie sesión para ver sus reservas.");
        }
        return email;
    }

    private ClienteSesion vista(String email, String nombre) {
        Huesped h = reservas.huespedDeCliente(email);
        return new ClienteSesion(email, h != null ? h.getNombre() : (nombre == null || "null".equals(nombre) ? "" : nombre),
                h != null ? h.getDocumento() : "", h != null && h.getTelefono() != null ? h.getTelefono() : "");
    }
}
