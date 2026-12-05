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
    public record Sesion(String usuario, String rol, String rolDescripcion, List<String> modificables,
                         String email, boolean dosPasos, boolean debeCambiarContrasena,
                         boolean dosPasosObligatorio, boolean debeConfigurarDosPasos) { }

    // ---------- Cuentas: 2FA, Google, restablecer contraseña ----------

    /** Respuesta del login cuando falta el código de la app autenticadora. */
    public record PasoCodigo(boolean requiereCodigo, String mensaje) { }

    public record Codigo(String codigo) { }

    public record TokenGoogle(String idToken) { }

    public record Olvido(String usuario) { }

    public record Restablecer(String token, String contrasena) { }

    public record CambioContrasena(String actual, String nueva) { }

    public record Contrasena(String contrasena) { }

    public record ConfiguracionDosPasos(String secreto, String qr) { }

    public record UsuarioDatos(String usuario, String email, String rol, String contrasena) { }

    /** Usuario del personal tal como lo ve el administrador (sin contraseña ni clave 2FA). */
    public record UsuarioVista(int idUsuario, String usuario, String email, String rol, String rolDescripcion,
                               boolean dosPasos, boolean debeCambiarContrasena) { }

    public record Opcion(String valor, String texto) { }

    /** Configuración pública para el navegador. firebase = null si no se configuró. */
    public record ConfiguracionPublica(Object firebase) { }

    /** Cliente conectado en la web pública. */
    public record ClienteSesion(String email, String nombre, String documento, String telefono) { }

    public record ReservaCliente(int codigo, String habitacion, LocalDate fechaIngreso, LocalDate fechaSalida,
                                 String temporada, BigDecimal total, String estado) { }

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
