package controller;

import service.AuthService;

/** GRASP Controller: inicio y cierre de sesión en la interfaz Swing. */
public class AuthController extends ControladorBase {

    private static final String ORIGEN = "escritorio";

    private final AuthService authService;

    public AuthController(AuthService authService, ContextoSesion contexto) {
        super(contexto);
        this.authService = authService;
    }

    public boolean iniciarSesion(String usuario, String contrasena) {
        return ejecutar(() -> {
            contexto().iniciar(authService.iniciarSesion(usuario, contrasena, ORIGEN));
            return true;
        }, "Sesión iniciada correctamente.");
    }

    public void cerrarSesion() {
        contexto().cerrar();
    }
}
