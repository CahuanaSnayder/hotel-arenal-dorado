package controller;

import model.Usuario;
import security.Permisos;
import security.Permisos.Modulo;
import security.Rol;

/**
 * Estado compartido por los controladores Swing de una sesión: el usuario conectado
 * (con su rol) y el último mensaje para mostrar en pantalla.
 */
public class ContextoSesion {

    private String mensaje = "";
    private Usuario usuario;

    public String getMensaje() {
        return mensaje;
    }

    void setMensaje(String mensaje) {
        this.mensaje = mensaje;
    }

    void iniciar(Usuario usuario) {
        this.usuario = usuario;
    }

    void cerrar() {
        this.usuario = null;
        this.mensaje = "";
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Rol getRol() {
        return usuario == null ? null : usuario.getRol();
    }

    public boolean puedeModificar(Modulo modulo) {
        return Permisos.puedeModificar(getRol(), modulo);
    }
}
