package dao;

import config.ConexionPostgres;
import model.Reserva;
import repository.ReservaRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Implementación PostgreSQL del contrato ReservaRepository. */
public class ReservaDAO extends DaoBase implements ReservaRepository {

    private static final String COLUMNAS = "id_reserva,id_huesped,id_habitacion,fecha_ingreso,"
            + "fecha_salida,temporada,costo_hospedaje,total,estado,fecha_registro";

    public ReservaDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public boolean registrar(Reserva r) {
        Integer id = insertar(error("No se pudo registrar la reserva."),
                "INSERT INTO reservas(id_huesped,id_habitacion,fecha_ingreso,fecha_salida,"
                        + "temporada,costo_hospedaje,total,estado,fecha_registro) VALUES(?,?,?,?,?,?,?,?,?)",
                r.getIdHuesped(), r.getIdHabitacion(), r.getFechaIngreso(), r.getFechaSalida(),
                r.getTemporada(), r.getCostoHospedaje(), r.getTotal(), r.getEstado(), r.getFechaRegistro());
        if (id == null) {
            return false;
        }
        r.setIdReserva(id);
        return true;
    }

    @Override
    public List<Reserva> listar() {
        return consultarLista(error("No se pudieron listar las reservas."), this::mapear,
                "SELECT " + COLUMNAS + " FROM reservas ORDER BY id_reserva");
    }

    @Override
    public List<Reserva> listarPorHuesped(int idHuesped) {
        return consultarLista(error("No se pudieron listar las reservas del huésped."), this::mapear,
                "SELECT " + COLUMNAS + " FROM reservas WHERE id_huesped=? ORDER BY fecha_ingreso", idHuesped);
    }

    @Override
    public Reserva buscarPorId(int idReserva) {
        return consultarUno(error("No se pudo buscar la reserva."), this::mapear,
                "SELECT " + COLUMNAS + " FROM reservas WHERE id_reserva=?", idReserva);
    }

    @Override
    public boolean actualizarEstado(Reserva r) {
        return actualizar(error("No se pudo actualizar el estado de la reserva."),
                "UPDATE reservas SET estado=? WHERE id_reserva=?", r.getEstado(), r.getIdReserva());
    }

    @Override
    public boolean eliminar(int idReserva) {
        return actualizar(error("No se pudo eliminar la reserva."),
                "DELETE FROM reservas WHERE id_reserva=?", idReserva);
    }

    @Override
    public boolean existeCruce(int idHabitacion, LocalDate ingreso, LocalDate salida) {
        return existe(error("No se pudo verificar la disponibilidad de la habitación."),
                "SELECT 1 FROM reservas WHERE id_habitacion=? "
                        + "AND estado IN ('PENDIENTE','CONFIRMADA','EN_CURSO') "
                        + "AND fecha_ingreso < ? AND fecha_salida > ? LIMIT 1",
                idHabitacion, salida, ingreso);
    }

    private Reserva mapear(ResultSet rs) throws SQLException {
        Reserva reserva = new Reserva();
        reserva.setIdReserva(rs.getInt("id_reserva"));
        reserva.setIdHuesped(rs.getInt("id_huesped"));
        reserva.setIdHabitacion(rs.getInt("id_habitacion"));
        reserva.setFechaIngreso(fecha(rs, "fecha_ingreso"));
        reserva.setFechaSalida(fecha(rs, "fecha_salida"));
        reserva.setTemporada(rs.getString("temporada"));
        reserva.setCostoHospedaje(rs.getBigDecimal("costo_hospedaje"));
        reserva.setTotal(rs.getBigDecimal("total"));
        reserva.setEstado(rs.getString("estado"));
        reserva.setFechaRegistro(fecha(rs, "fecha_registro"));
        return reserva;
    }
}
