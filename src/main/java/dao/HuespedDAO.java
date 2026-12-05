package dao;

import config.ConexionPostgres;
import model.Huesped;
import repository.HuespedRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Implementación PostgreSQL del contrato HuespedRepository. */
public class HuespedDAO extends DaoBase implements HuespedRepository {

    private static final String COLUMNAS = "id_huesped,nombre,documento,email,telefono,fecha_registro";

    public HuespedDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public boolean registrar(Huesped h) {
        Integer id = insertar(error("No se pudo registrar el huésped.")
                        .siDuplicado("Ya existe un huésped con ese documento o correo."),
                "INSERT INTO huespedes(nombre,documento,email,telefono,fecha_registro) VALUES(?,?,?,?,?)",
                h.getNombre(), h.getDocumento(), h.getEmail(), h.getTelefono(), h.getFechaRegistro());
        if (id == null) {
            return false;
        }
        h.setIdHuesped(id);
        return true;
    }

    @Override
    public List<Huesped> listar() {
        return consultarLista(error("No se pudieron listar los huéspedes."), this::mapear,
                "SELECT " + COLUMNAS + " FROM huespedes ORDER BY id_huesped");
    }

    @Override
    public Huesped buscarPorId(int idHuesped) {
        return consultarUno(error("No se pudo buscar el huésped."), this::mapear,
                "SELECT " + COLUMNAS + " FROM huespedes WHERE id_huesped=?", idHuesped);
    }

    @Override
    public Huesped buscarPorDocumento(String documento) {
        return consultarUno(error("No se pudo buscar el huésped."), this::mapear,
                "SELECT " + COLUMNAS + " FROM huespedes WHERE documento=?", documento);
    }

    @Override
    public Huesped buscarPorEmail(String email) {
        return consultarUno(error("No se pudo buscar el huésped."), this::mapear,
                "SELECT " + COLUMNAS + " FROM huespedes WHERE LOWER(email)=LOWER(?)", email);
    }

    @Override
    public boolean actualizar(Huesped h) {
        return actualizar(error("No se pudo actualizar el huésped.")
                        .siDuplicado("Ya existe otro huésped con ese documento o correo."),
                "UPDATE huespedes SET nombre=?, documento=?, email=?, telefono=? WHERE id_huesped=?",
                h.getNombre(), h.getDocumento(), h.getEmail(), h.getTelefono(), h.getIdHuesped());
    }

    @Override
    public boolean eliminar(int idHuesped) {
        return actualizar(error("No se pudo eliminar el huésped.")
                        .siReferenciado("No se puede eliminar el huésped porque tiene reservas registradas."),
                "DELETE FROM huespedes WHERE id_huesped=?", idHuesped);
    }

    private Huesped mapear(ResultSet rs) throws SQLException {
        Huesped huesped = new Huesped();
        huesped.setIdHuesped(rs.getInt("id_huesped"));
        huesped.setNombre(rs.getString("nombre"));
        huesped.setDocumento(rs.getString("documento"));
        huesped.setEmail(rs.getString("email"));
        huesped.setTelefono(rs.getString("telefono"));
        huesped.setFechaRegistro(fecha(rs, "fecha_registro"));
        return huesped;
    }
}
