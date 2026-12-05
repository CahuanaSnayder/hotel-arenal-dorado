package controller;

import config.ContenedorDependencias;
import security.Permisos.Modulo;
import security.Rol;

/**
 * Punto de acceso de la interfaz Swing: crea un controlador por módulo
 * (cada uno con una sola responsabilidad) que comparten el contexto de la sesión
 * (usuario, rol y último mensaje). Los objetos de negocio vienen del
 * ContenedorDependencias, que se crea una sola vez en Main.
 */
public class SistemaController {

    private final ContextoSesion contexto = new ContextoSesion();
    private final AuthController auth;
    private final HuespedController huespedes;
    private final HabitacionController habitaciones;
    private final ServicioController servicios;
    private final ReservaController reservas;
    private final ReporteController reportes;

    public SistemaController(ContenedorDependencias contenedor) {
        auth = new AuthController(contenedor.authService(), contenedor.cuentaService(), contexto);
        huespedes = new HuespedController(contenedor.huespedService(), contexto);
        habitaciones = new HabitacionController(contenedor.habitacionService(), contexto);
        servicios = new ServicioController(contenedor.servicioHotelService(), contexto);
        reservas = new ReservaController(contenedor.reservaFacade(), contexto);
        reportes = new ReporteController(contenedor.reporteFactory(), contexto);
    }

    public String getUltimoMensaje() {
        return contexto.getMensaje();
    }

    public Rol getRol() {
        return contexto.getRol();
    }

    /** Las ventanas lo usan para deshabilitar los botones que el rol no puede usar. */
    public boolean puedeModificar(Modulo modulo) {
        return contexto.puedeModificar(modulo);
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
