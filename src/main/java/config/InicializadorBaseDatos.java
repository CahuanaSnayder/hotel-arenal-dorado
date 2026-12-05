package config;

import util.PasswordUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Deja la base lista al iniciar la aplicación, sin pasos manuales (útil al desplegar en la nube):
 * - Si la base está vacía, ejecuta el script completo (tablas + datos de ejemplo).
 * - Siempre aplica la migración de cuentas, que es idempotente (no borra datos).
 * - En una instalación nueva, ADMIN_CONTRASENA_INICIAL reemplaza la contraseña de ejemplo del
 *   administrador y ADMIN_EMAIL le asigna un correo (para restablecer la contraseña y entrar con Google).
 */
public final class InicializadorBaseDatos {

    private static final String ESQUEMA = "db/sistema_reservas_hotel.sql";
    private static final String MIGRACION = "db/migracion_cuentas.sql";

    private final ConexionPostgres conexion;

    public InicializadorBaseDatos(ConexionPostgres conexion) {
        this.conexion = conexion;
    }

    public void preparar() {
        try (Connection con = conexion.conectar()) {
            if (!existeTablaUsuarios(con)) {
                ejecutarScript(con, ESQUEMA);
                aplicarDatosIniciales(con);
                System.out.println("Base de datos creada con el script " + ESQUEMA + ".");
            }
            ejecutarScript(con, MIGRACION);
            asignarCorreoAdmin(con);
        } catch (SQLException e) {
            throw new exception.DataAccessException("No se pudo preparar la base de datos.", e);
        }
    }

    private static boolean existeTablaUsuarios(Connection con) throws SQLException {
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT to_regclass('usuarios') IS NOT NULL")) {
            return rs.next() && rs.getBoolean(1);
        }
    }

    private static void ejecutarScript(Connection con, String recurso) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.execute(leer(recurso)); // el driver de PostgreSQL acepta varias sentencias seguidas
        }
    }

    private static void aplicarDatosIniciales(Connection con) throws SQLException {
        String contrasena = System.getenv("ADMIN_CONTRASENA_INICIAL");
        if (contrasena != null && !contrasena.isBlank()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE usuarios SET contrasena=? WHERE usuario='admin'")) {
                ps.setString(1, PasswordUtil.hash(contrasena.trim()));
                ps.executeUpdate();
            }
        }
    }

    private static void asignarCorreoAdmin(Connection con) throws SQLException {
        String email = System.getenv("ADMIN_EMAIL");
        if (email != null && !email.isBlank()) {
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE usuarios SET email=? WHERE usuario='admin' AND email IS NULL "
                            + "AND NOT EXISTS (SELECT 1 FROM usuarios WHERE LOWER(email)=LOWER(?))")) {
                ps.setString(1, email.trim().toLowerCase());
                ps.setString(2, email.trim());
                ps.executeUpdate();
            }
        }
    }

    private static String leer(String recurso) {
        try (InputStream in = InicializadorBaseDatos.class.getClassLoader().getResourceAsStream(recurso)) {
            if (in == null) {
                throw new IllegalStateException("No se encontró el script " + recurso + " en el classpath.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer " + recurso + ".", e);
        }
    }
}
