package controller;

import service.AuthService;

/** GRASP Controller: inicio de sesión. */
public class AuthController extends ControladorBase {

    private final AuthService authService;

    public AuthController(AuthService authService, MensajeOperacion mensajes) {
        super(mensajes);
        this.authService = authService;
    }

    public boolean iniciarSesion(String usuario, String contrasena) {
        return ejecutar(() -> authService.iniciarSesion(usuario, contrasena), "Sesión iniciada correctamente.");
    }
}
