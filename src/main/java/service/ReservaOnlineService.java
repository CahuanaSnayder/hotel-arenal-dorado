package service;

import model.Habitacion;
import model.Huesped;
import model.Reserva;
import patterns.behavioral.strategy.CalendarioTemporadas;
import patterns.behavioral.strategy.TarifaSelector;
import patterns.behavioral.strategy.TarifaStrategy;
import patterns.structural.facade.ReservaFacade;
import repository.HabitacionRepository;
import repository.HuespedRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

/**
 * Reservas hechas por el público desde la web del hotel (sin iniciar sesión).
 *
 * Como cualquier persona puede llamar a estos métodos, todo se valida aquí:
 * fechas razonables, estadía máxima, capacidad de la habitación y datos del huésped.
 * La reserva queda PENDIENTE; el personal la confirma (y cobra) desde el panel.
 */
public class ReservaOnlineService {

    public static final int NOCHES_MAXIMAS = 30;
    public static final int DIAS_ANTICIPACION_MAXIMA = 365;
    public static final int HUESPEDES_MAXIMOS = 8;

    /** Habitación disponible con el precio total de la estadía ya calculado. */
    public record Opcion(Habitacion habitacion, BigDecimal total) { }

    public record Disponibilidad(String temporada, long noches, List<Opcion> opciones) { }

    public record Solicitud(int idHabitacion, LocalDate ingreso, LocalDate salida, int huespedes,
                            String nombre, String documento, String email, String telefono) { }

    private final HabitacionRepository habitaciones;
    private final HuespedRepository huespedes;
    private final HuespedService huespedService;
    private final ReservaFacade facade;
    private final TarifaSelector tarifas;
    private final CalendarioTemporadas calendario;
    private final Clock reloj;

    public ReservaOnlineService(HabitacionRepository habitaciones, HuespedRepository huespedes,
                                HuespedService huespedService, ReservaFacade facade,
                                TarifaSelector tarifas, CalendarioTemporadas calendario, Clock reloj) {
        this.habitaciones = habitaciones;
        this.huespedes = huespedes;
        this.huespedService = huespedService;
        this.facade = facade;
        this.tarifas = tarifas;
        this.calendario = calendario;
        this.reloj = reloj;
    }

    /** Habitaciones libres para esas fechas y cantidad de personas, con su precio total. */
    public Disponibilidad consultar(LocalDate ingreso, LocalDate salida, int cantidadHuespedes) {
        long noches = validarEstadia(ingreso, salida, cantidadHuespedes);
        String temporada = calendario.temporadaPara(ingreso);
        TarifaStrategy tarifa = tarifas.seleccionar(temporada);
        List<Opcion> opciones = habitaciones.listarDisponibles(ingreso, salida, cantidadHuespedes).stream()
                .map(h -> new Opcion(h, tarifa.calcular(h.getPrecioNoche(), noches).setScale(2, RoundingMode.HALF_UP)))
                .toList();
        return new Disponibilidad(temporada, noches, opciones);
    }

    /** Registra (o reutiliza) al huésped y crea la reserva PENDIENTE a través del Facade. */
    public Reserva reservar(Solicitud s) {
        if (s == null) {
            throw new IllegalArgumentException("Complete los datos de la reserva.");
        }
        validarEstadia(s.ingreso(), s.salida(), s.huespedes());
        Habitacion habitacion = s.idHabitacion() <= 0 ? null : habitaciones.buscarPorId(s.idHabitacion());
        if (habitacion == null) {
            throw new IllegalArgumentException("La habitación seleccionada no existe.");
        }
        if (habitacion.getCapacidad() < s.huespedes()) {
            throw new IllegalArgumentException("La habitación elegida es para máximo "
                    + habitacion.getCapacidad() + " persona(s).");
        }
        Huesped huesped = obtenerHuesped(s);
        return facade.registrarReserva(huesped.getIdHuesped(), habitacion.getIdHabitacion(),
                s.ingreso(), s.salida(), calendario.temporadaPara(s.ingreso()));
    }

    /**
     * Si el documento ya existe, solo se reutiliza cuando el correo coincide; así nadie puede
     * hacer reservas a nombre de otra persona conociendo solo su documento.
     */
    private Huesped obtenerHuesped(Solicitud s) {
        huespedService.validar(s.nombre(), s.documento(), s.email(), s.telefono());
        Huesped existente = huespedes.buscarPorDocumento(s.documento().trim());
        if (existente == null) {
            return huespedService.registrarYObtener(s.nombre(), s.documento(), s.email(), s.telefono());
        }
        if (!existente.getEmail().equalsIgnoreCase(s.email().trim().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Ese documento ya está registrado con otro correo. "
                    + "Use el correo de su registro o comuníquese con recepción.");
        }
        return existente;
    }

    // ----- Cuenta del cliente (inició sesión con Google o correo mediante Firebase) -----

    /** Reservas del cliente: las de su ficha de huésped, encontrada por el correo verificado. */
    public List<Reserva> reservasDeCliente(String emailVerificado) {
        Huesped h = huespedes.buscarPorEmail(emailVerificado);
        return h == null ? List.of() : facade.listarReservasDeHuesped(h.getIdHuesped()).stream()
                .sorted(java.util.Comparator.comparing(Reserva::getFechaIngreso).reversed())
                .toList();
    }

    /** Ficha de huésped del cliente, si ya reservó alguna vez (para completar el formulario). */
    public Huesped huespedDeCliente(String emailVerificado) {
        return huespedes.buscarPorEmail(emailVerificado);
    }

    /** El cliente solo puede cancelar sus propias reservas pendientes (las pagadas se ven con recepción). */
    public void cancelarDeCliente(String emailVerificado, int idReserva) {
        Huesped h = huespedes.buscarPorEmail(emailVerificado);
        Reserva r = facade.buscarReserva(idReserva);
        if (h == null || r == null || r.getIdHuesped() != h.getIdHuesped()) {
            throw new IllegalArgumentException("La reserva no existe.");
        }
        if (!"PENDIENTE".equals(r.getEstado())) {
            throw new IllegalStateException("Solo puede cancelar en línea las reservas pendientes de pago. "
                    + "Para las demás comuníquese con recepción.");
        }
        facade.cancelarReserva(idReserva);
    }

    private long validarEstadia(LocalDate ingreso, LocalDate salida, int cantidadHuespedes) {
        if (ingreso == null || salida == null) {
            throw new IllegalArgumentException("Indique las fechas de ingreso y salida.");
        }
        LocalDate hoy = LocalDate.now(reloj);
        if (ingreso.isBefore(hoy)) {
            throw new IllegalArgumentException("La fecha de ingreso no puede ser anterior a hoy.");
        }
        if (ingreso.isAfter(hoy.plusDays(DIAS_ANTICIPACION_MAXIMA))) {
            throw new IllegalArgumentException("Solo se aceptan reservas con hasta un año de anticipación.");
        }
        long noches = ChronoUnit.DAYS.between(ingreso, salida);
        if (noches <= 0) {
            throw new IllegalArgumentException("La fecha de salida debe ser posterior a la de ingreso.");
        }
        if (noches > NOCHES_MAXIMAS) {
            throw new IllegalArgumentException("La estadía máxima en línea es de " + NOCHES_MAXIMAS + " noches.");
        }
        if (cantidadHuespedes < 1 || cantidadHuespedes > HUESPEDES_MAXIMOS) {
            throw new IllegalArgumentException("Indique entre 1 y " + HUESPEDES_MAXIMOS + " huéspedes.");
        }
        return noches;
    }
}
