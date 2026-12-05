package dao;

import config.ConexionPostgres;
import model.Usuario;
import repository.UsuarioRepository;
import security.Rol;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Implementación PostgreSQL del contrato UsuarioRepository. */
public class UsuarioDAO extends DaoBase implements UsuarioRepository {

    private static final String COLUMNAS = "id_usuario,usuario,contrasena,rol,email,totp_secreto,totp_activo,debe_cambiar_contrasena";

    public UsuarioDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public Usuario buscarPorUsuario(String usuario) {
        return consultarUno(error("No se pudo consultar el usuario."), UsuarioDAO::mapear,
                "SELECT " + COLUMNAS + " FROM usuarios WHERE usuario=?", usuario);
    }

    @Override
    public Usuario buscarPorId(int idUsuario) {
        return consultarUno(error("No se pudo consultar el usuario."), UsuarioDAO::mapear,
                "SELECT " + COLUMNAS + " FROM usuarios WHERE id_usuario=?", idUsuario);
    }

    @Override
    public Usuario buscarPorEmail(String email) {
        return consultarUno(error("No se pudo consultar el usuario."), UsuarioDAO::mapear,
                "SELECT " + COLUMNAS + " FROM usuarios WHERE LOWER(email)=LOWER(?)", email);
    }

    @Override
    public List<Usuario> listar() {
        return consultarLista(error("No se pudieron listar los usuarios."), UsuarioDAO::mapear,
                "SELECT " + COLUMNAS + " FROM usuarios ORDER BY usuario");
    }

    @Override
    public boolean registrar(Usuario u) {
        Integer id = insertar(error("No se pudo registrar el usuario.")
                        .siDuplicado("Ya existe un usuario con ese nombre o correo."),
                "INSERT INTO usuarios (usuario,contrasena,rol,email,debe_cambiar_contrasena) VALUES (?,?,?,?,?)",
                u.getUsuario(), u.getContrasena(), u.getRol().name(), u.getEmail(), u.isDebeCambiarContrasena());
        if (id == null) {
            return false;
        }
        u.setIdUsuario(id);
        return true;
    }

    @Override
    public boolean actualizarDatos(Usuario u) {
        return actualizar(error("No se pudo actualizar el usuario.")
                        .siDuplicado("Ese correo ya pertenece a otro usuario."),
                "UPDATE usuarios SET email=?, rol=? WHERE id_usuario=?",
                u.getEmail(), u.getRol().name(), u.getIdUsuario());
    }

    @Override
    public boolean eliminar(int idUsuario) {
        return actualizar(error("No se pudo eliminar el usuario."),
                "DELETE FROM usuarios WHERE id_usuario=?", idUsuario);
    }

    @Override
    public boolean actualizarContrasena(int idUsuario, String contrasenaHash) {
        return actualizar(error("No se pudo actualizar la contraseña."),
                "UPDATE usuarios SET contrasena=?, debe_cambiar_contrasena=FALSE WHERE id_usuario=?",
                contrasenaHash, idUsuario);
    }

    @Override
    public boolean marcarCambioObligatorio(int idUsuario) {
        return actualizar(error("No se pudo actualizar el usuario."),
                "UPDATE usuarios SET debe_cambiar_contrasena=TRUE WHERE id_usuario=?", idUsuario);
    }

    @Override
    public boolean actualizarTotp(int idUsuario, String secreto, boolean activo) {
        return actualizar(error("No se pudo guardar la verificación en dos pasos."),
                "UPDATE usuarios SET totp_secreto=?, totp_activo=? WHERE id_usuario=?", secreto, activo, idUsuario);
    }

    private static Usuario mapear(ResultSet rs) throws SQLException {
        Usuario u = new Usuario(rs.getInt("id_usuario"), rs.getString("usuario"),
                rs.getString("contrasena"), Rol.desde(rs.getString("rol")));
        u.setEmail(rs.getString("email"));
        u.setTotpSecreto(rs.getString("totp_secreto"));
        u.setTotpActivo(rs.getBoolean("totp_activo"));
        u.setDebeCambiarContrasena(rs.getBoolean("debe_cambiar_contrasena"));
        return u;
    }
}
