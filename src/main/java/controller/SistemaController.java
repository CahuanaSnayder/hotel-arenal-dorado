package controller;

/**
 * Punto de acceso de la interfaz Swing: crea un controlador por módulo
 * (cada uno con una sola responsabilidad) y comparte el mensaje de la última operación.
 */
public class SistemaController {

    private final MensajeOperacion mensajes = new MensajeOperacion();
    private final AuthController auth;
    private final HuespedController huespedes;
    private final HabitacionController habitaciones;
    private final ServicioController servicios;
    private final ReservaController reservas;
    private final ReporteController reportes;

    public SistemaController() {
        this(Repositorios.postgres());
    }

    public SistemaController(Repositorios repositorios) {
        auth = new AuthController(repositorios.usuarios(), mensajes);
        huespedes = new HuespedController(repositorios.huespedes(), mensajes);
        habitaciones = new HabitacionController(repositorios.habitaciones(), mensajes);
        servicios = new ServicioController(repositorios.servicios(), mensajes);
        reservas = new ReservaController(repositorios, mensajes);
        reportes = new ReporteController(repositorios, mensajes);
    }

    public String getUltimoMensaje() {
        return mensajes.getTexto();
    }

    public AuthController auth() {
        return auth;
    }

    public HuespedController huespedes() {
        return huespedes;
    }

    public HabitacionController habitaciones() {
        return habitaciones;
    }

    public ServicioController servicios() {
        return servicios;
    }

    public ReservaController reservas() {
        return reservas;
    }

    public ReporteController reportes() {
        return reportes;
    }
}
