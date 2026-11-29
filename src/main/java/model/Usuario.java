package model;

import security.Rol;

public class Usuario {

    private int idUsuario;
    private String usuario;
    private String contrasena;
    private Rol rol = Rol.CONSULTA;

    public Usuario() {
    }

    public Usuario(int idUsuario, String usuario, String contrasena) {
        this(idUsuario, usuario, contrasena, Rol.CONSULTA);
    }

    public Usuario(int idUsuario, String usuario, String contrasena, Rol rol) {
        this.idUsuario = idUsuario;
        this.usuario = usuario;
        this.contrasena = contrasena;
        this.rol = rol == null ? Rol.CONSULTA : rol;
    }

    public int getIdUsuario() { return idUsuario; }
    public void setIdUsuario(int idUsuario) { this.idUsuario = idUsuario; }
    public String getUsuario() { return usuario; }
    public void setUsuario(String usuario) { this.usuario = usuario; }
    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasena) { this.contrasena = contrasena; }
    public Rol getRol() { return rol; }
    public void setRol(Rol rol) { this.rol = rol == null ? Rol.CONSULTA : rol; }
}
