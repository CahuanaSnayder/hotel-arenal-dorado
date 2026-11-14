package controller;

import model.Habitacion;
import repository.HabitacionRepository;
import service.HabitacionService;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/** GRASP Controller: mantenimiento de habitaciones. */
public class HabitacionController extends ControladorBase {

    private final HabitacionService service;

    public HabitacionController(HabitacionRepository habitaciones, MensajeOperacion mensajes) {
        super(mensajes);
        this.service = new HabitacionService(habitaciones);
    }

    public boolean registrar(String numero, String tipo, int capacidad, BigDecimal precio) {
        return ejecutar(() -> service.registrar(numero, tipo, capacidad, precio),
                "Habitación registrada correctamente.");
    }

    public boolean actualizar(int id, String numero, String tipo, int capacidad, BigDecimal precio) {
        return ejecutar(() -> service.actualizar(id, numero, tipo, capacidad, precio),
                "Habitación actualizada correctamente.");
    }

    public boolean eliminar(int id) {
        return ejecutar(() -> service.eliminar(id), "Habitación eliminada correctamente.");
    }

    public List<Habitacion> listar() {
        return consultar(service::listar, Collections.emptyList());
    }

    public List<String> tipos() {
        return HabitacionService.TIPOS;
    }
}
