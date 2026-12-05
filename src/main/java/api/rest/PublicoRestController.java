package api.rest;

import api.rest.Solicitudes.ConfiguracionPublica;
import api.rest.Solicitudes.DisponibilidadPublica;
import api.rest.Solicitudes.HabitacionPublica;
import api.rest.Solicitudes.OpcionPublica;
import api.rest.Solicitudes.ReservaConfirmada;
import api.rest.Solicitudes.ReservaWeb;
import api.seguridad.VerificadorFirebase;
import jakarta.servlet.http.HttpServletRequest;
import model.Habitacion;
import model.Reserva;
import model.Servicio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import security.LimitadorIntentos;
import service.HabitacionService;
import service.ReservaOnlineService;
import service.ReservaOnlineService.Disponibilidad;
import service.ReservaOnlineService.Solicitud;
import service.ServicioHotelService;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

/**
 * API de la web pública: no requiere sesión, por eso:
 * - Solo expone datos públicos (habitaciones, servicios, disponibilidad); nunca huéspedes ni reservas.
 * - Limita las peticiones por IP para evitar abuso y spam de reservas.
 * - Usa una trampa para bots (campo oculto "sitioWeb").
 * - Toda la validación de negocio está en ReservaOnlineService.
 */
@RestController
@RequestMapping("/api/publico")
public class PublicoRestController {

    private static final Logger LOG = LoggerFactory.getLogger(PublicoRestController.class);

    private final ReservaOnlineService reservas;
    private final HabitacionService habitaciones;
    private final ServicioHotelService servicios;
    private final VerificadorFirebase firebase;

    private final LimitadorIntentos limiteConsultas = new LimitadorIntentos(60, Duration.ofMinutes(1));
    private final LimitadorIntentos limiteReservas = new LimitadorIntentos(5, Duration.ofMinutes(10));

    public PublicoRestController(ReservaOnlineService reservas, HabitacionService habitaciones,
                                 ServicioHotelService servicios, VerificadorFirebase firebase) {
        this.reservas = reservas;
        this.habitaciones = habitaciones;
        this.servicios = servicios;
        this.firebase = firebase;
    }

    /** Configuración pública de Firebase para los botones "Continuar con Google" (null si no está configurado). */
    @GetMapping("/config")
    public ConfiguracionPublica configuracion() {
        return new ConfiguracionPublica(firebase.habilitado() ? firebase.configuracion() : null);
    }

    @GetMapping("/habitaciones")
    public List<HabitacionPublica> habitaciones(HttpServletRequest request) {
        controlar(limiteConsultas, request);
        return habitaciones.listar().stream().map(PublicoRestController::publica).toList();
    }

    @GetMapping("/servicios")
    public List<Servicio> servicios(HttpServletRequest request) {
        controlar(limiteConsultas, request);
        return servicios.listar();
    }

    @GetMapping("/disponibilidad")
    public DisponibilidadPublica disponibilidad(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ingreso,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate salida,
            @RequestParam(defaultValue = "1") int huespedes,
            HttpServletRequest request) {
        controlar(limiteConsultas, request);
        Disponibilidad d = reservas.consultar(ingreso, salida, huespedes);
        return new DisponibilidadPublica(d.temporada(), d.noches(), d.opciones().stream()
                .map(o -> new OpcionPublica(publica(o.habitacion()), o.total()))
                .toList());
    }

    @PostMapping("/reservas")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservaConfirmada reservar(@RequestBody ReservaWeb d, HttpServletRequest request) {
        controlar(limiteReservas, request);
        if (d.sitioWeb() != null && !d.sitioWeb().isBlank()) {
            LOG.warn("Reserva web descartada por trampa anti-bots: ip={}", request.getRemoteAddr());
            throw new IllegalArgumentException("No se pudo procesar la solicitud.");
        }
        // Con la cuenta iniciada, la reserva siempre va al correo verificado del cliente
        String emailCuenta = ClienteRestController.emailDe(request);
        Reserva r = reservas.reservar(new Solicitud(d.idHabitacion(), d.fechaIngreso(), d.fechaSalida(),
                d.huespedes(), d.nombre(), d.documento(), emailCuenta != null ? emailCuenta : d.email(), d.telefono()));
        LOG.info("Reserva web #{} registrada desde ip={}", r.getIdReserva(), request.getRemoteAddr());
        return new ReservaConfirmada(r.getIdReserva(),
                "Guarde su código de reserva. Recepción se comunicará con usted para confirmar el pago.",
                r.getCostoHospedaje(), r.getTemporada());
    }

    private static void controlar(LimitadorIntentos limitador, HttpServletRequest request) {
        if (!limitador.intentar(request.getRemoteAddr())) {
            throw new SecurityException("Demasiadas solicitudes. Espere unos minutos e intente de nuevo.");
        }
    }

    private static HabitacionPublica publica(Habitacion h) {
        return new HabitacionPublica(h.getIdHabitacion(), h.getNumero(), h.getTipo(), h.getCapacidad(),
                h.getPrecioNoche());
    }
}
