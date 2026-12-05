package security;

/**
 * La verificación en dos pasos (TOTP) es obligatoria para todo el personal: aunque alguien adivine
 * o robe una contraseña, no entra sin el código del celular del dueño de la cuenta.
 * Solo se puede volver opcional con la variable de entorno DOS_PASOS_OBLIGATORIO=false
 * (por ejemplo, en una instalación local de pruebas).
 */
public final class PoliticaDosPasos {

    private PoliticaDosPasos() {
    }

    public static boolean obligatoriaPorEntorno() {
        String valor = System.getenv("DOS_PASOS_OBLIGATORIO");
        return valor == null || valor.isBlank() || !valor.trim().equalsIgnoreCase("false");
    }
}
