package security;

import java.util.Set;

/**
 * Pasos que una sesión debe completar antes de usar el sistema, en este orden:
 * 1. Cambiar la contraseña inicial o débil.
 * 2. Configurar la verificación en dos pasos (si es obligatoria y no la tiene).
 * Mientras haya un paso pendiente, solo se permiten las rutas de ese paso.
 */
public final class PasosObligatorios {

    private static final Set<String> RUTAS_CAMBIO = Set.of("/api/cuenta", "/api/cuenta/contrasena");
    private static final Set<String> RUTAS_DOS_PASOS =
            Set.of("/api/cuenta", "/api/cuenta/dos-pasos/preparar", "/api/cuenta/dos-pasos/activar");

    private PasosObligatorios() {
    }

    /** Devuelve el motivo del rechazo, o null si la ruta está permitida en el paso actual. */
    public static String bloqueo(boolean debeCambiarContrasena, boolean debeConfigurarDosPasos, String ruta) {
        if (debeCambiarContrasena) {
            // Primer paso: aunque también falte la 2FA, primero se cambia la contraseña.
            return RUTAS_CAMBIO.contains(ruta) ? null : "Debe cambiar su contraseña antes de usar el sistema.";
        }
        if (debeConfigurarDosPasos) {
            return RUTAS_DOS_PASOS.contains(ruta) ? null
                    : "Debe activar la verificación en dos pasos antes de usar el sistema.";
        }
        return null;
    }
}
