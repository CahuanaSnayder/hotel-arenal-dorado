package dao;

import config.ConexionPostgres;
import model.Usuario;
import repository.UsuarioRepository;
import security.Rol;

/** Implementación PostgreSQL del contrato UsuarioRepository. */
public class UsuarioDAO extends DaoBase implements UsuarioRepository {

    public UsuarioDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public Usuario buscarPorUsuario(String usuario) {
        return consultarUno(error("No se pudo consultar el usuario."),
                rs -> new Usuario(rs.getInt("id_usuario"), rs.getString("usuario"),
                        rs.getString("contrasena"), Rol.desde(rs.getString("rol"))),
                "SELECT id_usuario,usuario,contrasena,rol FROM usuarios WHERE usuario=?", usuario);
    }

    @Override
    public boolean actualizarContrasena(int idUsuario, String contrasenaHash) {
        return actualizar(error("No se pudo actualizar la contraseña."),
                "UPDATE usuarios SET contrasena=? WHERE id_usuario=?", contrasenaHash, idUsuario);
    }
}
