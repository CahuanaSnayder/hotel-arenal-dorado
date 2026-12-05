package repository;

import java.time.LocalDateTime;

/** Tokens de un solo uso para restablecer la contraseña. Solo se guarda su hash. */
public interface TokenRepository {

    /** Guarda un token nuevo; invalida los anteriores del mismo usuario. */
    void guardar(int idUsuario, String tokenHash, LocalDateTime expira);

    /**
     * Marca el token como usado y devuelve el id del usuario, solo si existe, no se usó y no venció.
     * Debe ser atómico: el mismo token no puede canjearse dos veces.
     *
     * @return id del usuario, o null si el token no es válido.
     */
    Integer canjear(String tokenHash, LocalDateTime ahora);
}
