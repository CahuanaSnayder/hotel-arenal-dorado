package repository;

import model.Usuario;

import java.util.List;

public interface UsuarioRepository {
    Usuario buscarPorUsuario(String usuario);
    Usuario buscarPorId(int idUsuario);
    /** Busca por correo sin distinguir mayúsculas. */
    Usuario buscarPorEmail(String email);
    List<Usuario> listar();
    /** Registra el usuario (con la contraseña ya convertida en hash) y le asigna el id generado. */
    boolean registrar(Usuario usuario);
    /** Actualiza correo y rol. */
    boolean actualizarDatos(Usuario usuario);
    boolean eliminar(int idUsuario);
    /** Guarda la contraseña nueva elegida por el propio usuario y quita el cambio obligatorio. */
    boolean actualizarContrasena(int idUsuario, String contrasenaHash);
    /** Obliga al usuario a cambiar su contraseña en el próximo ingreso (inicial o débil). */
    boolean marcarCambioObligatorio(int idUsuario);
    /** Guarda la clave TOTP y si la verificación en dos pasos está activa. */
    boolean actualizarTotp(int idUsuario, String secreto, boolean activo);
}
