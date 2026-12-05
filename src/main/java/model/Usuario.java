package model;

import security.Rol;

public class Usuario {

    private int idUsuario;
    private String usuario;
    private String contrasena;
    private Rol rol = Rol.CONSULTA;
    private String email;
    private String totpSecreto;
    private boolean totpActivo;
    private boolean debeCambiarContrasena;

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
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTotpSecreto() { return totpSecreto; }
    public void setTotpSecreto(String totpSecreto) { this.totpSecreto = totpSecreto; }
    /** true si la cuenta exige el código de la app autenticadora al iniciar sesión (2FA). */
    public boolean isTotpActivo() { return totpActivo; }
    public void setTotpActivo(boolean totpActivo) { this.totpActivo = totpActivo; }
    /** true si la contraseña es inicial o débil: solo puede cambiarla hasta que lo haga. */
    public boolean isDebeCambiarContrasena() { return debeCambiarContrasena; }
    public void setDebeCambiarContrasena(boolean debeCambiarContrasena) { this.debeCambiarContrasena = debeCambiarContrasena; }
}
