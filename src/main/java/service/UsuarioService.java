package service;

import model.Usuario;
import repository.UsuarioRepository;
import security.PoliticaContrasena;
import security.Rol;
import util.PasswordUtil;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Administración de las cuentas del personal (solo ADMIN). */
public class UsuarioService {

    private static final Pattern USUARIO = Pattern.compile("[A-Za-z0-9._-]{3,50}");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]{1,64}@[^@\\s]+\\.[^@\\s]{2,}$");

    private final UsuarioRepository repository;

    public UsuarioService(UsuarioRepository repository) {
        this.repository = repository;
    }

    public List<Usuario> listar() {
        return repository.listar();
    }

    public Usuario registrar(String usuario, String email, String rol, String contrasena) {
        if (usuario == null || !USUARIO.matcher(usuario.trim()).matches()) {
            throw new IllegalArgumentException("El usuario debe tener de 3 a 50 letras, números, punto, guion o guion bajo.");
        }
        PoliticaContrasena.validar(contrasena, usuario.trim());
        Usuario u = new Usuario(0, usuario.trim(), PasswordUtil.hash(contrasena), rolValido(rol));
        u.setEmail(normalizarEmail(email));
        u.setDebeCambiarContrasena(true); // la eligió el administrador: el dueño debe cambiarla al ingresar
        if (!repository.registrar(u)) {
            throw new IllegalStateException("No se pudo registrar el usuario.");
        }
        return u;
    }

    public void actualizar(int idUsuario, String email, String rol, int idAdministrador) {
        Usuario u = existente(idUsuario);
        Rol nuevoRol = rolValido(rol);
        if (idUsuario == idAdministrador && nuevoRol != Rol.ADMIN) {
            throw new IllegalArgumentException("No puede quitarse a sí mismo el rol de administrador.");
        }
        u.setEmail(normalizarEmail(email));
        u.setRol(nuevoRol);
        repository.actualizarDatos(u);
    }

    public void eliminar(int idUsuario, int idAdministrador) {
        existente(idUsuario);
        if (idUsuario == idAdministrador) {
            throw new IllegalArgumentException("No puede eliminar su propia cuenta.");
        }
        repository.eliminar(idUsuario);
    }

    /** Para quien perdió el celular: el administrador le quita la verificación en dos pasos. */
    public void quitarDosPasos(int idUsuario) {
        existente(idUsuario);
        repository.actualizarTotp(idUsuario, null, false);
    }

    private Usuario existente(int idUsuario) {
        Usuario u = repository.buscarPorId(idUsuario);
        if (u == null) {
            throw new IllegalArgumentException("El usuario no existe.");
        }
        return u;
    }

    private static Rol rolValido(String rol) {
        try {
            return Rol.valueOf(rol == null ? "" : rol.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Elija un rol válido.");
        }
    }

    /** Correo opcional; si se indica, debe ser válido (sirve para restablecer la contraseña y entrar con Google). */
    static String normalizarEmail(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String limpio = email.trim().toLowerCase(Locale.ROOT);
        if (limpio.length() > 120 || !EMAIL.matcher(limpio).matches()) {
            throw new IllegalArgumentException("El correo no es válido.");
        }
        return limpio;
    }
}
