package controller;

import security.Permisos.Modulo;
import model.Huesped;
import service.HuespedService;

import java.util.Collections;
import java.util.List;

/** GRASP Controller: mantenimiento de huéspedes. */
public class HuespedController extends ControladorBase {

    private final HuespedService service;

    public HuespedController(HuespedService service, ContextoSesion contexto) {
        super(contexto);
        this.service = service;
    }

    public boolean registrar(String nombre, String documento, String email, String telefono) {
        return modificar(Modulo.HUESPEDES, () -> service.registrar(nombre, documento, email, telefono),
                "Huésped registrado correctamente.");
    }

    public boolean actualizar(int id, String nombre, String documento, String email, String telefono) {
        return modificar(Modulo.HUESPEDES, () -> service.actualizar(id, nombre, documento, email, telefono),
                "Huésped actualizado correctamente.");
    }

    public boolean eliminar(int id) {
        return modificar(Modulo.HUESPEDES, () -> service.eliminar(id), "Huésped eliminado correctamente.");
    }

    public List<Huesped> listar() {
        return consultar(service::listar, Collections.emptyList());
    }
}
