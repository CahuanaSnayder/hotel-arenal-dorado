package dao;

import config.ConexionPostgres;
import repository.TokenRepository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/** Tokens para restablecer la contraseña (PostgreSQL). */
public class TokenDAO extends DaoBase implements TokenRepository {

    public TokenDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public void guardar(int idUsuario, String tokenHash, LocalDateTime expira) {
        enTransaccion(error("No se pudo generar el enlace para restablecer la contraseña."), con -> {
            actualizar(con, "UPDATE tokens_restablecimiento SET usado=TRUE WHERE id_usuario=? AND NOT usado", idUsuario);
            actualizar(con, "INSERT INTO tokens_restablecimiento (id_usuario,token_hash,expira) VALUES (?,?,?)",
                    idUsuario, tokenHash, Timestamp.valueOf(expira));
            return null;
        });
    }

    @Override
    public Integer canjear(String tokenHash, LocalDateTime ahora) {
        // UPDATE ... RETURNING: marcar y leer en una sola sentencia atómica
        List<Integer> ids = conConexion(error("No se pudo validar el enlace."), con -> consultarLista(con,
                rs -> rs.getInt(1),
                "UPDATE tokens_restablecimiento SET usado=TRUE "
                        + "WHERE token_hash=? AND NOT usado AND expira > ? RETURNING id_usuario",
                tokenHash, Timestamp.valueOf(ahora)));
        return ids.isEmpty() ? null : ids.get(0);
    }
}
