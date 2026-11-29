import config.PoolConexiones;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/**
 * Mide cuánto acelera el Object Pool (config.PoolConexiones) frente a abrir una conexión
 * nueva por consulta. Requiere PostgreSQL en marcha con la base del proyecto.
 * Ejecutar como clase main (la contraseña se toma de DB_PASSWORD; por defecto "admin").
 */
public class BenchmarkPool {
    static final String URL = "jdbc:postgresql://localhost:5432/sistema_reservas_hotel";
    static final String SQL = "SELECT id_habitacion,numero,tipo,capacidad,precio_noche FROM habitaciones ORDER BY numero";

    interface Fuente { Connection get() throws Exception; }

    static long medir(Fuente f, int n) throws Exception {
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) {
            try (Connection c = f.get(); PreparedStatement ps = c.prepareStatement(SQL); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { rs.getString(2); }
            }
        }
        return (System.nanoTime() - t0) / 1_000_000;
    }

    public static void main(String[] a) throws Exception {
        Class.forName("org.postgresql.Driver");
        String user = "postgres";
        String pass = System.getenv("DB_PASSWORD") != null ? System.getenv("DB_PASSWORD") : "admin";
        int n = 200;
        Fuente directa = () -> DriverManager.getConnection(URL, user, pass);
        PoolConexiones pool = new PoolConexiones(() -> DriverManager.getConnection(URL, user, pass), 10, 5000);
        medir(directa, 10); medir(pool::obtener, 10); // calentamiento
        long sinPool = medir(directa, n);
        long conPool = medir(pool::obtener, n);
        System.out.printf("%d consultas sin pool: %d ms (%.1f ms c/u)%n", n, sinPool, sinPool / (double) n);
        System.out.printf("%d consultas con pool: %d ms (%.1f ms c/u)%n", n, conPool, conPool / (double) n);
        System.out.printf("Mejora: %.1fx más rápido%n", sinPool / (double) conPool);
    }
}
