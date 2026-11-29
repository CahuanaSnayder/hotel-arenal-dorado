package dao;

import config.ConexionPostgres;
import model.Servicio;
import repository.ServicioRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Implementación PostgreSQL del contrato ServicioRepository. */
public class ServicioDAO extends DaoBase implements ServicioRepository {

    private static final String COLUMNAS = "id_servicio,nombre,precio";

    public ServicioDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public boolean registrar(Servicio s) {
        return actualizar(error("No se pudo registrar el servicio."),
                "INSERT INTO servicios(nombre,precio) VALUES(?,?)", s.getNombre(), s.getPrecio());
    }

    @Override
    public List<Servicio> listar() {
        return consultarLista(error("No se pudieron listar los servicios."), this::mapear,
                "SELECT " + COLUMNAS + " FROM servicios ORDER BY id_servicio");
    }

    @Override
    public Servicio buscarPorId(int idServicio) {
        return consultarUno(error("No se pudo buscar el servicio."), this::mapear,
                "SELECT " + COLUMNAS + " FROM servicios WHERE id_servicio=?", idServicio);
    }

    @Override
    public boolean actualizar(Servicio s) {
        return actualizar(error("No se pudo actualizar el servicio."),
                "UPDATE servicios SET nombre=?, precio=? WHERE id_servicio=?",
                s.getNombre(), s.getPrecio(), s.getIdServicio());
    }

    @Override
    public boolean eliminar(int idServicio) {
        return actualizar(error("No se pudo eliminar el servicio.")
                        .siReferenciado("No se puede eliminar el servicio porque ya fue consumido en reservas."),
                "DELETE FROM servicios WHERE id_servicio=?", idServicio);
    }

    private Servicio mapear(ResultSet rs) throws SQLException {
        return new Servicio(rs.getInt("id_servicio"), rs.getString("nombre"), rs.getBigDecimal("precio"));
    }
}
