package dao;

import config.ConexionPostgres;
import exception.DataAccessException;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * PATRÓN DE COMPORTAMIENTO: TEMPLATE METHOD.
 *
 * Define una sola vez el algoritmo de acceso a datos: abrir la conexión, preparar la
 * sentencia, asignar parámetros, ejecutar, cerrar recursos y traducir el error.
 * Cada DAO solo aporta el SQL, los parámetros y el mapeo de filas.
 *
 * La conexión se recibe por el constructor, así la dependencia queda explícita.
 */
public abstract class DaoBase {

    private static final String DUPLICADO = "23505";
    private static final String REFERENCIADO = "23503";

    private final ConexionPostgres conexion;

    protected DaoBase(ConexionPostgres conexion) {
        this.conexion = Objects.requireNonNull(conexion, "conexion");
    }

    /** Convierte una fila del ResultSet en un objeto del modelo. */
    @FunctionalInterface
    protected interface MapeadorFila<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    /** Trabajo que se ejecuta sobre una conexión ya abierta. */
    @FunctionalInterface
    protected interface OperacionConexion<T> {
        T ejecutar(Connection con) throws SQLException;
    }

    /** Mensajes de error de una operación, con variantes para restricciones de PostgreSQL. */
    protected static final class MensajeError {
        private final String general;
        private final String siDuplicado;
        private final String siReferenciado;

        private MensajeError(String general, String siDuplicado, String siReferenciado) {
            this.general = general;
            this.siDuplicado = siDuplicado;
            this.siReferenciado = siReferenciado;
        }

        /** Mensaje cuando se viola una restricción UNIQUE. */
        public MensajeError siDuplicado(String mensaje) {
            return new MensajeError(general, mensaje, siReferenciado);
        }

        /** Mensaje cuando se viola una clave foránea (el registro está en uso). */
        public MensajeError siReferenciado(String mensaje) {
            return new MensajeError(general, siDuplicado, mensaje);
        }

        private DataAccessException traducir(SQLException e) {
            String estado = e.getSQLState();
            if (siDuplicado != null && DUPLICADO.equals(estado)) {
                return new DataAccessException(siDuplicado, e);
            }
            if (siReferenciado != null && REFERENCIADO.equals(estado)) {
                return new DataAccessException(siReferenciado, e);
            }
            return new DataAccessException(general, e);
        }
    }

    protected static MensajeError error(String mensaje) {
        return new MensajeError(mensaje, null, null);
    }

    // ----- Método plantilla -----------------------------------------------------

    /** Abre la conexión, ejecuta la operación, la cierra y traduce cualquier SQLException. */
    protected final <T> T conConexion(MensajeError error, OperacionConexion<T> operacion) {
        try (Connection con = conexion.conectar()) {
            return operacion.ejecutar(con);
        } catch (SQLException e) {
            throw error.traducir(e);
        }
    }

    /** Igual que {@link #conConexion}, pero todo dentro de una transacción con commit/rollback. */
    protected final <T> T enTransaccion(MensajeError error, OperacionConexion<T> operacion) {
        return conConexion(error, con -> {
            con.setAutoCommit(false);
            try {
                T resultado = operacion.ejecutar(con);
                con.commit();
                return resultado;
            } catch (SQLException | RuntimeException e) {
                rollbackSilencioso(con);
                throw e;
            }
        });
    }

    // ----- Operaciones comunes construidas sobre la plantilla --------------------

    protected final <T> List<T> consultarLista(MensajeError error, MapeadorFila<T> mapeador,
                                               String sql, Object... parametros) {
        return conConexion(error, con -> consultarLista(con, mapeador, sql, parametros));
    }

    protected final <T> T consultarUno(MensajeError error, MapeadorFila<T> mapeador,
                                       String sql, Object... parametros) {
        List<T> resultado = consultarLista(error, mapeador, sql, parametros);
        return resultado.isEmpty() ? null : resultado.get(0);
    }

    protected final boolean existe(MensajeError error, String sql, Object... parametros) {
        return conConexion(error, con -> {
            try (PreparedStatement ps = preparar(con, sql, parametros);
                 ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        });
    }

    /** INSERT/UPDATE/DELETE: devuelve true si afectó al menos una fila. */
    protected final boolean actualizar(MensajeError error, String sql, Object... parametros) {
        return conConexion(error, con -> actualizar(con, sql, parametros) > 0);
    }

    /** INSERT que devuelve la clave generada, o null si no se insertó nada. */
    protected final Integer insertar(MensajeError error, String sql, Object... parametros) {
        return conConexion(error, con -> insertar(con, sql, parametros));
    }

    // ----- Variantes sobre una conexión abierta (para usar dentro de transacciones) ---

    protected final <T> List<T> consultarLista(Connection con, MapeadorFila<T> mapeador,
                                               String sql, Object... parametros) throws SQLException {
        List<T> lista = new ArrayList<>();
        try (PreparedStatement ps = preparar(con, sql, parametros);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapeador.mapear(rs));
            }
        }
        return lista;
    }

    protected final int actualizar(Connection con, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement ps = preparar(con, sql, parametros)) {
            return ps.executeUpdate();
        }
    }

    protected final Integer insertar(Connection con, String sql, Object... parametros) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            asignarParametros(ps, parametros);
            if (ps.executeUpdate() == 0) {
                return null;
            }
            try (ResultSet claves = ps.getGeneratedKeys()) {
                return claves.next() ? claves.getInt(1) : null;
            }
        }
    }

    /** Lee una fecha que puede ser NULL. */
    protected static LocalDate fecha(ResultSet rs, String columna) throws SQLException {
        Date valor = rs.getDate(columna);
        return valor == null ? null : valor.toLocalDate();
    }

    private PreparedStatement preparar(Connection con, String sql, Object... parametros) throws SQLException {
        PreparedStatement ps = con.prepareStatement(sql);
        try {
            asignarParametros(ps, parametros);
            return ps;
        } catch (SQLException e) {
            ps.close();
            throw e;
        }
    }

    private static void asignarParametros(PreparedStatement ps, Object... parametros) throws SQLException {
        for (int i = 0; i < parametros.length; i++) {
            Object valor = parametros[i];
            ps.setObject(i + 1, valor instanceof LocalDate f ? Date.valueOf(f) : valor);
        }
    }

    private static void rollbackSilencioso(Connection con) {
        try {
            con.rollback();
        } catch (SQLException ignored) {
            // Se conserva la excepción original.
        }
    }
}
