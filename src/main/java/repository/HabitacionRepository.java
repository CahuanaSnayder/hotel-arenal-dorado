package repository;

import model.Habitacion;

import java.time.LocalDate;
import java.util.List;

public interface HabitacionRepository {
    boolean registrar(Habitacion habitacion);
    List<Habitacion> listar();
    Habitacion buscarPorId(int idHabitacion);
    boolean actualizar(Habitacion habitacion);
    boolean eliminar(int idHabitacion);

    /** Habitaciones con capacidad suficiente y sin reservas activas que se crucen con las fechas. */
    List<Habitacion> listarDisponibles(LocalDate ingreso, LocalDate salida, int capacidadMinima);
}
