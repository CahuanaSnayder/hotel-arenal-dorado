package controller;

import model.Huesped;
import service.HuespedService;

import java.util.Collections;
import java.util.List;

/** GRASP Controller: mantenimiento de huéspedes. */
public class HuespedController extends ControladorBase {

    private final HuespedService service;

    public HuespedController(HuespedService service, MensajeOperacion mensajes) {
        super(mensajes);
        this.service = service;
    }

    public boolean registrar(String nombre, String documento, String email, String telefono) {
        return ejecutar(() -> service.registrar(nombre, documento, email, telefono),
                "Huésped registrado correctamente.");
    }

    public boolean actualizar(int id, String nombre, String documento, String email, String telefono) {
        return ejecutar(() -> service.actualizar(id, nombre, documento, email, telefono),
                "Huésped actualizado correctamente.");
    }

    public boolean eliminar(int id) {
        return ejecutar(() -> service.eliminar(id), "Huésped eliminado correctamente.");
    }

    public List<Huesped> listar() {
        return consultar(service::listar, Collections.emptyList());
    }
}
