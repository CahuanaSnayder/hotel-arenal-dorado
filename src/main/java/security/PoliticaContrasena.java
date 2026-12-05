package security;

/** Reglas mínimas para una contraseña nueva del personal. */
public final class PoliticaContrasena {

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
    }
}
