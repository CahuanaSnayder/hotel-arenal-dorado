package security;

import java.util.Locale;
import java.util.Set;

/** Reglas mínimas para una contraseña nueva del personal. */
public final class PoliticaContrasena {

    /**
     * Contraseñas que no se aceptan aunque cumplan las reglas: las de ejemplo que se publicaron
     * en la documentación y algunas de las más usadas.
     */
    private static final Set<String> PROHIBIDAS = Set.of(
            "oasis956$", "oasis201$", "oasis690$", "admin123", "admin1234", "password1", "password123",
            "contrasena1", "contraseña1", "hotel123", "hotel1234", "12345678a", "a12345678", "qwerty123");

    public static final int LONGITUD_MINIMA = 8;
    public static final int LONGITUD_MAXIMA = 100;

    private PoliticaContrasena() {
    }

    public static void validar(String contrasena, String usuario) {
        if (contrasena == null || contrasena.length() < LONGITUD_MINIMA) {
            throw new IllegalArgumentException("La contraseña debe tener al menos " + LONGITUD_MINIMA + " caracteres.");
        }
        if (contrasena.length() > LONGITUD_MAXIMA) {
            throw new IllegalArgumentException("La contraseña es demasiado larga.");
        }
        if (!contrasena.matches(".*[A-Za-zÁÉÍÓÚáéíóúÑñ].*") || !contrasena.matches(".*\\d.*")) {
            throw new IllegalArgumentException("La contraseña debe combinar letras y números.");
        }
        if (usuario != null && contrasena.toLowerCase().contains(usuario.toLowerCase())) {
            throw new IllegalArgumentException("La contraseña no puede contener el nombre de usuario.");
        }
        if (PROHIBIDAS.contains(contrasena.toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Esa contraseña es conocida o fue publicada. Elija otra.");
        }
    }

    /** true si la contraseña cumple las reglas (se usa al ingresar para detectar contraseñas débiles). */
    public static boolean cumple(String contrasena, String usuario) {
        try {
            validar(contrasena, usuario);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
