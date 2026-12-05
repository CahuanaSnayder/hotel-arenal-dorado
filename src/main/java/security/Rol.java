package security;

import java.util.Locale;

/** Roles del personal. Cada uno define qué módulos puede modificar (ver {@link Permisos}). */
public enum Rol {
    ADMIN("Administrador"),
    GERENCIA("Gerencia"),
    RECEPCION("Recepción"),
    SERVICIOS("Encargado de servicios"),
    CONSULTA("Solo consulta");

    private final String descripcion;

    Rol(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }

    /** Convierte el texto guardado en la base; un valor desconocido recibe el rol con menos permisos. */
    public static Rol desde(String valor) {
        if (valor == null) {
            return CONSULTA;
        }
        try {
            return valueOf(valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return CONSULTA;
        }
    }
}
