package controller;

import config.ContenedorDependencias;

/**
 * Punto de acceso de la interfaz Swing: crea un controlador por módulo
 * (cada uno con una sola responsabilidad) y comparte el mensaje de la última operación.
 * Los objetos de negocio vienen del ContenedorDependencias, que se crea una sola vez en Main.
 */
public class SistemaController {

    private final MensajeOperacion mensajes = new MensajeOperacion();
    private final AuthController auth;
    private final HuespedController huespedes;
    private final HabitacionController habitaciones;
    private final ServicioController servicios;
    private final ReservaController reservas;
    private final ReporteController reportes;

    public SistemaController(ContenedorDependencias contenedor) {
        auth = new AuthController(contenedor.authService(), mensajes);
        huespedes = new HuespedController(contenedor.huespedService(), mensajes);
        habitaciones = new HabitacionController(contenedor.habitacionService(), mensajes);
        servicios = new ServicioController(contenedor.servicioHotelService(), mensajes);
        reservas = new ReservaController(contenedor.reservaFacade(), mensajes);
        reportes = new ReporteController(contenedor.reporteFactory(), mensajes);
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
