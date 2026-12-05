package config;

import java.util.regex.Pattern;

/**
 * Dirección del panel del personal. Por defecto es "/admin/", pero en internet conviene una ruta
 * que solo conozca el personal (variable de entorno PANEL_RUTA, por ejemplo "acceso-7f3k9q"):
 * así los robots que prueban "/admin" en todos los sitios ni siquiera encuentran el login.
 * No reemplaza a la contraseña ni a la verificación en dos pasos; es una capa más.
 */
public final class RutaPanel {

    public static final String PREDETERMINADA = "admin";
    private static final Pattern VALIDA = Pattern.compile("[A-Za-z0-9_-]{6,64}");

    private RutaPanel() {
    }

    /** Ruta configurada en PANEL_RUTA, sin barras (por ejemplo "acceso-7f3k9q"). */
    public static String ruta() {
        return desde(System.getenv("PANEL_RUTA"));
    }

    public static String desde(String valor) {
        if (valor == null || valor.isBlank()) {
            return PREDETERMINADA;
        }
        String ruta = valor.trim().replaceAll("^/+|/+$", "");
        if (!VALIDA.matcher(ruta).matches() || ruta.equalsIgnoreCase("api") || ruta.equalsIgnoreCase("js")
                || ruta.equalsIgnoreCase("css")) {
            throw new IllegalStateException("PANEL_RUTA no es válida: use de 6 a 64 letras, números, "
                    + "guiones o guiones bajos (por ejemplo, acceso-7f3k9q).");
        }
        return ruta;
    }

    /** true si el panel se movió de "/admin/" a una ruta secreta. */
    public static boolean esSecreta(String ruta) {
        return !PREDETERMINADA.equals(ruta);
    }
}
