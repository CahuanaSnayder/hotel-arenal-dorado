package controller;

import model.Usuario;
import service.AuthService;
import service.CuentaService;
import service.CuentaService.ConfiguracionTotp;

/** GRASP Controller: inicio y cierre de sesión en la interfaz Swing. */
public class AuthController extends ControladorBase {

    private static final String ORIGEN = "escritorio";

    private final AuthService authService;
    private final CuentaService cuentas;

    public AuthController(AuthService authService, CuentaService cuentas, ContextoSesion contexto) {
        super(contexto);
        this.authService = authService;
        this.cuentas = cuentas;
    }

    /**
     * Pasos: contraseña → código 2FA (si la tiene) → cambio obligatorio de contraseña (si es inicial
     * o débil) → configurar la verificación en dos pasos (si es obligatoria y no la tiene).
     * Solo al completar todos se abre la sesión.
     */
    public boolean iniciarSesion(String usuario, String contrasena, PasosInicioSesion pasos) {
        return ejecutar(() -> {
            Usuario u = authService.iniciarSesion(usuario, contrasena, ORIGEN);
            if (authService.requiereSegundoFactor(u)) {
                String codigo = pasos.pedirCodigo();
                if (codigo == null) {
                    throw new IllegalArgumentException("Inicio de sesión cancelado.");
                }
                authService.verificarSegundoFactor(u, codigo, ORIGEN);
            }
            if (u.isDebeCambiarContrasena()) {
                cambiarObligatoria(u, contrasena, pasos);
            }
            if (authService.debeConfigurarDosPasos(u)) {
                configurarDosPasos(u, pasos);
            }
            contexto().iniciar(u);
            return true;
        }, "Sesión iniciada correctamente.");
    }

    /** No deja entrar hasta que elija una contraseña válida o cancele. */
    private void cambiarObligatoria(Usuario u, String actual, PasosInicioSesion pasos) {
        String motivo = "Su contraseña es inicial o débil. Elija una nueva: mínimo 8 caracteres, "
                + "con letras y números, sin su nombre de usuario.";
        while (true) {
            String nueva = pasos.pedirNuevaContrasena(motivo);
            if (nueva == null) {
                throw new IllegalArgumentException("Debe cambiar su contraseña para ingresar.");
            }
            try {
                cuentas.cambiarContrasena(u.getIdUsuario(), actual, nueva);
                u.setDebeCambiarContrasena(false);
                return;
            } catch (IllegalArgumentException e) {
                motivo = e.getMessage();
            }
        }
    }

    /** No deja entrar hasta que la app autenticadora quede vinculada con un código correcto, o cancele. */
    private void configurarDosPasos(Usuario u, PasosInicioSesion pasos) {
        ConfiguracionTotp configuracion = cuentas.prepararTotp(u.getIdUsuario());
        String mensaje = "La verificación en dos pasos es obligatoria. Escanee el código QR con Google "
                + "Authenticator o Microsoft Authenticator y escriba el código de 6 dígitos.";
        while (true) {
            String codigo = pasos.configurarDosPasos(configuracion, mensaje);
            if (codigo == null) {
                throw new IllegalArgumentException("Debe activar la verificación en dos pasos para ingresar.");
            }
            try {
                cuentas.activarTotp(u.getIdUsuario(), configuracion.secreto(), codigo.replaceAll("\\s", ""));
                u.setTotpSecreto(configuracion.secreto());
                u.setTotpActivo(true);
                return;
            } catch (IllegalArgumentException e) {
                mensaje = e.getMessage();
            }
        }
    }

    public void cerrarSesion() {
        contexto().cerrar();
    }
}
