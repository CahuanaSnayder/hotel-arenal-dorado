package controller;

import security.Permisos.Modulo;
import model.Habitacion;
import service.HabitacionService;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

/** GRASP Controller: mantenimiento de habitaciones. */
public class HabitacionController extends ControladorBase {

    private final HabitacionService service;

    public HabitacionController(HabitacionService service, ContextoSesion contexto) {
        super(contexto);
        this.service = service;
    }

    public boolean registrar(String numero, String tipo, int capacidad, BigDecimal precio) {
        return modificar(Modulo.HABITACIONES, () -> service.registrar(numero, tipo, capacidad, precio),
                "Habitación registrada correctamente.");
    }

    public boolean actualizar(int id, String numero, String tipo, int capacidad, BigDecimal precio) {
        return modificar(Modulo.HABITACIONES, () -> service.actualizar(id, numero, tipo, capacidad, precio),
                "Habitación actualizada correctamente.");
    }

    public boolean eliminar(int id) {
        return modificar(Modulo.HABITACIONES, () -> service.eliminar(id), "Habitación eliminada correctamente.");
    }

    public List<Habitacion> listar() {
        return consultar(service::listar, Collections.emptyList());
    }

    public List<String> tipos() {
        return HabitacionService.TIPOS;
    }
}
