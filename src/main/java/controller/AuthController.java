package controller;

import model.Usuario;
import service.AuthService;
import service.CuentaService;

import java.util.function.Function;
import java.util.function.Supplier;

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
     * @param pedirCodigo          se llama solo si la cuenta tiene verificación en dos pasos; devuelve el
     *                             código de la app autenticadora (o null si el usuario canceló).
     * @param pedirNuevaContrasena se llama si la contraseña es inicial o débil; recibe el motivo (o el error
     *                             del intento anterior) y devuelve la contraseña nueva (o null si canceló).
     */
    public boolean iniciarSesion(String usuario, String contrasena, Supplier<String> pedirCodigo,
                                 Function<String, String> pedirNuevaContrasena) {
        return ejecutar(() -> {
            Usuario u = authService.iniciarSesion(usuario, contrasena, ORIGEN);
            if (authService.requiereSegundoFactor(u)) {
                String codigo = pedirCodigo.get();
                if (codigo == null) {
                    throw new IllegalArgumentException("Inicio de sesión cancelado.");
                }
                authService.verificarSegundoFactor(u, codigo, ORIGEN);
            }
            if (u.isDebeCambiarContrasena()) {
                cambiarObligatoria(u, contrasena, pedirNuevaContrasena);
            }
            contexto().iniciar(u);
            return true;
        }, "Sesión iniciada correctamente.");
    }

    /** No deja entrar hasta que elija una contraseña válida o cancele. */
    private void cambiarObligatoria(Usuario u, String actual, Function<String, String> pedirNuevaContrasena) {
        String motivo = "Su contraseña es inicial o débil. Elija una nueva: mínimo 8 caracteres, "
                + "con letras y números, sin su nombre de usuario.";
        while (true) {
            String nueva = pedirNuevaContrasena.apply(motivo);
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

    public void cerrarSesion() {
        contexto().cerrar();
    }
}
