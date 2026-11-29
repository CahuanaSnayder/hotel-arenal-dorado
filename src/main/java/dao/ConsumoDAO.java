package dao;

import config.ConexionPostgres;
import model.ConsumoServicio;
import model.Reserva;
import repository.ConsumoRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

/** Registra y elimina consumos recalculando el total de la reserva en una sola transacción. */
public class ConsumoDAO extends DaoBase implements ConsumoRepository {

    private static final String COLUMNAS = "id_consumo,id_reserva,id_servicio,cantidad,subtotal";
    private static final String LISTAR_POR_RESERVA =
            "SELECT " + COLUMNAS + " FROM consumos_servicio WHERE id_reserva=? ORDER BY id_consumo";

    public ConsumoDAO(ConexionPostgres conexion) {
        super(conexion);
    }

    @Override
    public List<ConsumoServicio> listarPorReserva(int idReserva) {
        return consultarLista(error("No se pudieron listar los consumos."), this::mapear,
                LISTAR_POR_RESERVA, idReserva);
    }

    @Override
    public ConsumoServicio buscarPorId(int idConsumo) {
        return consultarUno(error("No se pudo buscar el consumo."), this::mapear,
                "SELECT " + COLUMNAS + " FROM consumos_servicio WHERE id_consumo=?", idConsumo);
    }

    @Override
    public boolean registrarYActualizarTotal(Reserva reserva, ConsumoServicio consumo) {
        return enTransaccion(error("No se pudo registrar el consumo."), con -> {
            bloquearReserva(con, reserva.getIdReserva());
            Integer id = insertar(con,
                    "INSERT INTO consumos_servicio(id_reserva,id_servicio,cantidad,subtotal) VALUES(?,?,?,?)",
                    consumo.getIdReserva(), consumo.getIdServicio(), consumo.getCantidad(), consumo.getSubtotal());
            if (id == null) {
                return false;
            }
            consumo.setIdConsumo(id);
            actualizarTotal(con, reserva);
            return true;
        });
    }

    @Override
    public boolean eliminarYActualizarTotal(Reserva reserva, int idConsumo) {
        return enTransaccion(error("No se pudo eliminar el consumo."), con -> {
            bloquearReserva(con, reserva.getIdReserva());
            if (actualizar(con, "DELETE FROM consumos_servicio WHERE id_consumo=? AND id_reserva=?",
                    idConsumo, reserva.getIdReserva()) == 0) {
                return false;
            }
            actualizarTotal(con, reserva);
            return true;
        });
    }

    /** Bloquea la fila de la reserva para que dos consumos simultáneos no pisen el total. */
    private void bloquearReserva(Connection con, int idReserva) throws SQLException {
        if (consultarLista(con, rs -> rs.getInt(1),
                "SELECT id_reserva FROM reservas WHERE id_reserva=? FOR UPDATE", idReserva).isEmpty()) {
            throw new SQLException("La reserva ya no existe.");
        }
    }

    private void actualizarTotal(Connection con, Reserva reserva) throws SQLException {
        List<ConsumoServicio> consumos = consultarLista(con, this::mapear, LISTAR_POR_RESERVA, reserva.getIdReserva());
        BigDecimal total = reserva.calcularTotal(consumos);
        if (actualizar(con, "UPDATE reservas SET total=? WHERE id_reserva=?", total, reserva.getIdReserva()) == 0) {
            throw new SQLException("La reserva ya no existe.");
        }
    }

    private ConsumoServicio mapear(ResultSet rs) throws SQLException {
        ConsumoServicio consumo = new ConsumoServicio();
        consumo.setIdConsumo(rs.getInt("id_consumo"));
        consumo.setIdReserva(rs.getInt("id_reserva"));
        consumo.setIdServicio(rs.getInt("id_servicio"));
        consumo.setCantidad(rs.getInt("cantidad"));
        consumo.setSubtotal(rs.getBigDecimal("subtotal"));
        return consumo;
    }
}
