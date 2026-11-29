package api.rest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Cuerpos JSON que recibe la API. */
public final class Solicitudes {

    private Solicitudes() {
    }

    public record Login(String usuario, String contrasena) { }

    public record HuespedDatos(String nombre, String documento, String email, String telefono) { }

    public record HabitacionDatos(String numero, String tipo, int capacidad, BigDecimal precioNoche) { }

    public record ServicioDatos(String nombre, BigDecimal precio) { }

    public record ReservaDatos(int idHuesped, int idHabitacion, LocalDate fechaIngreso,
                               LocalDate fechaSalida, String temporada) { }

    public record ConsumoDatos(int idServicio, int cantidad) { }

    /** Respuesta estándar de las operaciones: un mensaje para mostrar al usuario. */
    public record Mensaje(String mensaje) { }

    /** Usuario conectado: el panel usa el rol y los módulos para mostrar u ocultar botones. */
    public record Sesion(String usuario, String rol, String rolDescripcion, List<String> modificables) { }

    // ---------- Web pública ----------

    /** Solicitud de reserva desde la web. sitioWeb es una trampa para bots: un humano la deja vacía. */
    public record ReservaWeb(int idHabitacion, LocalDate fechaIngreso, LocalDate fechaSalida, int huespedes,
                             String nombre, String documento, String email, String telefono,
                             String sitioWeb) { }

    public record HabitacionPublica(int idHabitacion, String numero, String tipo, int capacidad,
                                    BigDecimal precioNoche) { }

    public record OpcionPublica(HabitacionPublica habitacion, BigDecimal total) { }

    public record DisponibilidadPublica(String temporada, long noches, List<OpcionPublica> opciones) { }

    public record ReservaConfirmada(int codigo, String mensaje, BigDecimal total, String temporada) { }
}
