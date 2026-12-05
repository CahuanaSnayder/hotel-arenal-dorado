package config;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * PATRÓN CREACIONAL: SINGLETON.
 *
 * Centraliza la configuración de PostgreSQL. Los valores pueden definirse con
 * propiedades Java (-Ddb.url, -Ddb.user, -Ddb.password) o variables de entorno
 * (DB_URL, DB_USER, DB_PASSWORD). En la nube (Railway, Render, Neon) basta con
 * DATABASE_URL en formato postgresql://usuario:clave@host:puerto/base.
 */
public final class ConexionPostgres {

    private static final DatosNube NUBE = DatosNube.desde(System.getenv("DATABASE_URL"));

    private static final String URL = obtenerConfiguracion(
            "db.url", "DB_URL", NUBE != null ? NUBE.url() : "jdbc:postgresql://localhost:5432/sistema_reservas_hotel");
    private static final String USER = obtenerConfiguracion(
            "db.user", "DB_USER", NUBE != null ? NUBE.usuario() : "postgres");
    private static final String PASSWORD = obtenerConfiguracion(
            "db.password", "DB_PASSWORD", NUBE != null ? NUBE.clave() : "admin");

    private static final int TAMANO_POOL = Integer.parseInt(obtenerConfiguracion(
            "db.pool", "DB_POOL", "10"));
    private static final long ESPERA_MAXIMA_MS = 5_000;

    /** Object Pool: reutiliza las conexiones en lugar de abrir una nueva por consulta. */
    private final PoolConexiones pool = new PoolConexiones(
            () -> DriverManager.getConnection(URL, USER, PASSWORD), TAMANO_POOL, ESPERA_MAXIMA_MS);

    private ConexionPostgres() {
    }

    private static class Holder {
        private static final ConexionPostgres INSTANCIA = new ConexionPostgres();
    }

    public static ConexionPostgres getInstancia() {
        return Holder.INSTANCIA;
    }

    /** Entrega una conexión del pool; al cerrarla (try-with-resources) vuelve al pool. */
    public Connection conectar() throws SQLException {
        return pool.obtener();
    }

    public void probarConexion() {
        try (Connection ignored = conectar()) {
            System.out.println("Conexión con PostgreSQL establecida.");
        } catch (SQLException e) {
            throw new exception.DataAccessException(
                    "No se pudo conectar a PostgreSQL. Verifique que la base "
                            + "'sistema_reservas_hotel' exista, que el script "
                            + "database/sistema_reservas_hotel.sql haya sido ejecutado "
                            + "y que las credenciales sean correctas.", e);
        }
    }

    private static String obtenerConfiguracion(String propiedad, String variableEntorno,
                                                String valorPredeterminado) {
        String valorPropiedad = System.getProperty(propiedad);
        if (valorPropiedad != null && !valorPropiedad.isBlank()) {
            return valorPropiedad.trim();
        }

        String valorEntorno = System.getenv(variableEntorno);
        if (valorEntorno != null && !valorEntorno.isBlank()) {
            return valorEntorno.trim();
        }
        return valorPredeterminado;
    }

    /** Convierte postgresql://usuario:clave@host:puerto/base?parametros en una URL JDBC. */
    public record DatosNube(String url, String usuario, String clave) {
        public static DatosNube desde(String valor) {
            if (valor == null || valor.isBlank()) {
                return null;
            }
            try {
                java.net.URI uri = java.net.URI.create(valor.trim());
                String[] credenciales = uri.getRawUserInfo() == null ? new String[0] : uri.getRawUserInfo().split(":", 2);
                String usuario = credenciales.length > 0 ? decodificar(credenciales[0]) : "postgres";
                String clave = credenciales.length > 1 ? decodificar(credenciales[1]) : "";
                String puerto = uri.getPort() == -1 ? "" : ":" + uri.getPort();
                String parametros = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
                return new DatosNube("jdbc:postgresql://" + uri.getHost() + puerto + uri.getRawPath() + parametros,
                        usuario, clave);
            } catch (IllegalArgumentException e) {
                throw new IllegalStateException("DATABASE_URL no tiene un formato válido.", e);
            }
        }

        private static String decodificar(String texto) {
            return java.net.URLDecoder.decode(texto.replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8);
        }
    }
}
