package dao;

import config.ConexionPostgres;
import model.Habitacion;
import repository.HabitacionRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Implementación PostgreSQL del contrato HabitacionRepository. */
public class HabitacionDAO extends DaoBase implements HabitacionRepository {

    private static final String COLUMNAS = "id_habitacion,numero,tipo,capacidad,precio_noche";

    public HabitacionDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public boolean registrar(Habitacion h) {
        return actualizar(error("No se pudo registrar la habitación.")
                        .siDuplicado("Ya existe una habitación con ese número."),
                "INSERT INTO habitaciones(numero,tipo,capacidad,precio_noche) VALUES(?,?,?,?)",
                h.getNumero(), h.getTipo(), h.getCapacidad(), h.getPrecioNoche());
    }

    @Override
    public List<Habitacion> listar() {
        return consultarLista(error("No se pudieron listar las habitaciones."), this::mapear,
                "SELECT " + COLUMNAS + " FROM habitaciones ORDER BY numero");
    }

    @Override
    public Habitacion buscarPorId(int idHabitacion) {
        return consultarUno(error("No se pudo buscar la habitación."), this::mapear,
                "SELECT " + COLUMNAS + " FROM habitaciones WHERE id_habitacion=?", idHabitacion);
    }

    @Override
    public boolean actualizar(Habitacion h) {
        return actualizar(error("No se pudo actualizar la habitación.")
                        .siDuplicado("Ya existe otra habitación con ese número."),
                "UPDATE habitaciones SET numero=?, tipo=?, capacidad=?, precio_noche=? WHERE id_habitacion=?",
                h.getNumero(), h.getTipo(), h.getCapacidad(), h.getPrecioNoche(), h.getIdHabitacion());
    }

    @Override
    public boolean eliminar(int idHabitacion) {
        return actualizar(error("No se pudo eliminar la habitación.")
                        .siReferenciado("No se puede eliminar la habitación porque tiene reservas registradas."),
                "DELETE FROM habitaciones WHERE id_habitacion=?", idHabitacion);
    }

    /**
     * Una sola consulta con NOT EXISTS en lugar de revisar habitación por habitación
     * (evita N+1 consultas). Usa el índice idx_reservas_habitacion_fechas.
     */
    @Override
    public List<Habitacion> listarDisponibles(LocalDate ingreso, LocalDate salida, int capacidadMinima) {
        return consultarLista(error("No se pudo consultar la disponibilidad."), this::mapear,
                "SELECT " + COLUMNAS + " FROM habitaciones h WHERE h.capacidad >= ? AND NOT EXISTS ("
                        + "SELECT 1 FROM reservas r WHERE r.id_habitacion = h.id_habitacion "
                        + "AND r.estado IN ('PENDIENTE','CONFIRMADA','EN_CURSO') "
                        + "AND r.fecha_ingreso < ? AND r.fecha_salida > ?) "
                        + "ORDER BY h.precio_noche, h.numero",
                capacidadMinima, salida, ingreso);
    }

    private Habitacion mapear(ResultSet rs) throws SQLException {
        return new Habitacion(
                rs.getInt("id_habitacion"),
                rs.getString("numero"),
                rs.getString("tipo"),
                rs.getInt("capacidad"),
                rs.getBigDecimal("precio_noche"));
    }
}
