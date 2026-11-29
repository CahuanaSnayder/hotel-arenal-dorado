package config;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PATRÓN CREACIONAL: OBJECT POOL.
 *
 * Abrir una conexión a PostgreSQL es lo más caro de cada consulta (red, autenticación,
 * creación del proceso en el servidor). El pool reutiliza un número fijo de conexiones:
 * - {@link #obtener()} entrega una conexión libre (o crea una si aún no se llegó al máximo).
 * - Cuando el DAO llama a close(), la conexión NO se cierra: vuelve al pool.
 *
 * Se entrega un Proxy dinámico de {@link Connection} para interceptar close() sin cambiar
 * el código de los DAO (siguen usando try-with-resources como con DriverManager).
 */
public final class PoolConexiones {

    /** Crea una conexión física nueva. */
    @FunctionalInterface
    public interface FabricaConexiones {
        Connection crear() throws SQLException;
    }

    private static final int SEGUNDOS_VALIDACION = 2;

    private final FabricaConexiones fabrica;
    private final BlockingQueue<Connection> libres;
    private final Semaphore permisos;
    private final long esperaMaximaMs;

    public PoolConexiones(FabricaConexiones fabrica, int tamanoMaximo, long esperaMaximaMs) {
        if (tamanoMaximo <= 0) {
            throw new IllegalArgumentException("El pool necesita al menos una conexión.");
        }
        this.fabrica = fabrica;
        this.libres = new ArrayBlockingQueue<>(tamanoMaximo);
        this.permisos = new Semaphore(tamanoMaximo, true);
        this.esperaMaximaMs = esperaMaximaMs;
    }

    /** Entrega una conexión lista para usar; al cerrarla vuelve al pool. */
    public Connection obtener() throws SQLException {
        try {
            if (!permisos.tryAcquire(esperaMaximaMs, TimeUnit.MILLISECONDS)) {
                throw new SQLException("No hay conexiones disponibles en este momento. Intente de nuevo.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("Se interrumpió la espera de una conexión.", e);
        }
        try {
            return envolver(conexionValida());
        } catch (SQLException | RuntimeException e) {
            permisos.release();
            throw e;
        }
    }

    /** Cantidad de conexiones físicas abiertas y libres (para pruebas y monitoreo). */
    public int libres() {
        return libres.size();
    }

    /** Toma una conexión libre que siga viva; si no hay, abre una nueva. */
    private Connection conexionValida() throws SQLException {
        Connection fisica;
        while ((fisica = libres.poll()) != null) {
            if (estaViva(fisica)) {
                return fisica;
            }
            cerrarSilencioso(fisica); // el servidor la cerró (reinicio, timeout): se descarta
        }
        return fabrica.crear();
    }

    private void devolver(Connection fisica) {
        try {
            if (!fisica.isClosed()) {
                if (!fisica.getAutoCommit()) {
                    fisica.rollback();          // nada pendiente de una transacción a medias
                    fisica.setAutoCommit(true);
                }
                if (libres.offer(fisica)) {
                    return;
                }
            }
            cerrarSilencioso(fisica);
        } catch (SQLException e) {
            cerrarSilencioso(fisica);
        } finally {
            permisos.release();
        }
    }

    private static boolean estaViva(Connection conexion) {
        try {
            return conexion.isValid(SEGUNDOS_VALIDACION);
        } catch (SQLException e) {
            return false;
        }
    }

    private static void cerrarSilencioso(Connection conexion) {
        try {
            conexion.close();
        } catch (SQLException ignored) {
            // Ya no se puede usar; no hay nada más que hacer.
        }
    }

    private Connection envolver(Connection fisica) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                new ConexionPrestada(fisica));
    }

    /** Intercepta close() e isClosed(); el resto de llamadas pasan a la conexión real. */
    private final class ConexionPrestada implements InvocationHandler {
        private final Connection fisica;
        private final AtomicBoolean devuelta = new AtomicBoolean(false);

        private ConexionPrestada(Connection fisica) {
            this.fisica = fisica;
        }

        @Override
        public Object invoke(Object proxy, Method metodo, Object[] argumentos) throws Throwable {
            switch (metodo.getName()) {
                case "close":
                    if (devuelta.compareAndSet(false, true)) {
                        devolver(fisica);
                    }
                    return null;
                case "isClosed":
                    return devuelta.get() || fisica.isClosed();
                case "unwrap", "isWrapperFor", "toString", "hashCode", "equals":
                    break;
                default:
                    if (devuelta.get()) {
                        throw new SQLException("La conexión ya fue devuelta al pool.");
                    }
            }
            try {
                return metodo.invoke(fisica, argumentos);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }
}
