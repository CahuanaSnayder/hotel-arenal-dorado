package controller;

import repository.UsuarioRepository;
import service.AuthService;

/** GRASP Controller: inicio de sesión. */
public class AuthController extends ControladorBase {

    private final AuthService authService;

    public AuthController(UsuarioRepository usuarios, MensajeOperacion mensajes) {
        super(mensajes);
        this.authService = new AuthService(usuarios);
    }

    public boolean iniciarSesion(String usuario, String contrasena) {
        return ejecutar(() -> authService.iniciarSesion(usuario, contrasena), "Sesión iniciada correctamente.");
    }
}
