package controller;

import model.Usuario;
import service.AuthService;

import java.util.function.Supplier;

/** GRASP Controller: inicio y cierre de sesión en la interfaz Swing. */
public class AuthController extends ControladorBase {

    private static final String ORIGEN = "escritorio";

    private final AuthService authService;

    public AuthController(AuthService authService, ContextoSesion contexto) {
        super(contexto);
        this.authService = authService;
    }

    /**
     * @param pedirCodigo se llama solo si la cuenta tiene verificación en dos pasos; devuelve el
     *                    código de la app autenticadora (o null si el usuario canceló).
     */
    public boolean iniciarSesion(String usuario, String contrasena, Supplier<String> pedirCodigo) {
        return ejecutar(() -> {
            Usuario u = authService.iniciarSesion(usuario, contrasena, ORIGEN);
            if (authService.requiereSegundoFactor(u)) {
                String codigo = pedirCodigo.get();
                if (codigo == null) {
                    throw new IllegalArgumentException("Inicio de sesión cancelado.");
                }
                authService.verificarSegundoFactor(u, codigo, ORIGEN);
            }
            contexto().iniciar(u);
            return true;
        }, "Sesión iniciada correctamente.");
    }

    public void cerrarSesion() {
        contexto().cerrar();
    }
}
