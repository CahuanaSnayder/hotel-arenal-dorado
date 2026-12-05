package security;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Matriz de permisos (control de acceso basado en roles).
 * Todos los roles pueden consultar; modificar depende del rol y del módulo.
 * La usan las dos interfaces: los controladores Swing y el interceptor de la API web,
 * así la regla está escrita en un solo lugar.
 */
public final class Permisos {

    public enum Modulo { HUESPEDES, HABITACIONES, SERVICIOS, RESERVAS, CONSUMOS, REPORTES }

    private static final Map<Rol, Set<Modulo>> MODIFICABLES = new EnumMap<>(Rol.class);

    static {
        MODIFICABLES.put(Rol.ADMIN, EnumSet.allOf(Modulo.class));
        // Recepción también carga consumos (por ejemplo, al hacer el check-out).
        MODIFICABLES.put(Rol.RECEPCION, EnumSet.of(Modulo.HUESPEDES, Modulo.RESERVAS, Modulo.CONSUMOS));
        // Encargado de servicios: solo registra y retira los consumos de las reservas.
        MODIFICABLES.put(Rol.SERVICIOS, EnumSet.of(Modulo.CONSUMOS));
        MODIFICABLES.put(Rol.GERENCIA, EnumSet.of(Modulo.HABITACIONES, Modulo.SERVICIOS));
        MODIFICABLES.put(Rol.CONSULTA, EnumSet.noneOf(Modulo.class));
    }

    private Permisos() {
    }

    public static boolean puedeModificar(Rol rol, Modulo modulo) {
        return rol != null && modulo != null && MODIFICABLES.get(rol).contains(modulo);
    }

    /** Módulos que el rol puede modificar (la interfaz web oculta los botones del resto). */
    public static Set<Modulo> modificables(Rol rol) {
        return rol == null ? Set.of() : Set.copyOf(MODIFICABLES.get(rol));
    }

    public static String mensajeDenegado(Rol rol) {
        return "Su rol (" + (rol == null ? "sin sesión" : rol.getDescripcion())
                + ") no tiene permiso para realizar esta operación.";
    }
}
