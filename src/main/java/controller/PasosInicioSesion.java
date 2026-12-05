package controller;

import service.CuentaService.ConfiguracionTotp;

/**
 * Lo que el inicio de sesión necesita preguntarle al usuario. La vista (Swing) lo implementa con
 * diálogos y el controlador no depende de ninguna clase de interfaz gráfica (DIP).
 * Cada método devuelve null si el usuario cancela.
 */
public interface PasosInicioSesion {

    /** Código de 6 dígitos de la app autenticadora (cuenta con verificación en dos pasos). */
    String pedirCodigo();

    /** Contraseña nueva cuando la actual es inicial o débil. {@code motivo} explica la regla o el error anterior. */
    String pedirNuevaContrasena(String motivo);

    /**
     * Configuración obligatoria de la verificación en dos pasos: mostrar el QR / la clave y pedir el
     * primer código. {@code mensaje} trae las instrucciones o el error del intento anterior.
     */
    String configurarDosPasos(ConfiguracionTotp configuracion, String mensaje);
}
